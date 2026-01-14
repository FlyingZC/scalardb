package com.scalar.db.storage.multistorage;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.ImmutableSet;
import com.google.inject.Inject;
import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.StorageInfo;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.api.VirtualTableInfo;
import com.scalar.db.api.VirtualTableJoinType;
import com.scalar.db.common.CoreError;
import com.scalar.db.common.StorageInfoImpl;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import com.scalar.db.service.StorageFactory;
import com.scalar.db.util.ScalarDbUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.concurrent.ThreadSafe;

/**
 * An implementation with multi-storage for {@link DistributedStorageAdmin}.
 *
 * <p>This implementation holds multiple DistributedStorageAdmin instances. It chooses an instance
 * on the basis of the specified configuration and a given operation.
 *
 * @author Toshihiro Suzuki
 */
@ThreadSafe
public class MultiStorageAdmin implements DistributedStorageAdmin { // 多存储管理器实现类，负责管理多个分布式存储实例，根据配置和操作选择合适的存储实例，线程安全

  /** @deprecated Will be removed in 5.0.0. */
  @Deprecated private final Map<String, DistributedStorageAdmin> tableAdminMap; // 已废弃：表名到存储管理器的映射表，用于根据表名选择特定的存储实例，将在5.0.0版本移除

  private final Map<String, AdminHolder> namespaceAdminMap; // 命名空间到存储管理器持有者的映射表，用于根据命名空间选择特定的存储实例
  private final AdminHolder defaultAdmin; // 默认存储管理器持有者，当没有明确映射时使用
  private final List<DistributedStorageAdmin> admins; // 所有存储管理器的列表，用于资源清理和升级操作

  @Inject
  public MultiStorageAdmin(DatabaseConfig databaseConfig) { // 构造函数，根据数据库配置初始化多存储管理器，使用Guice依赖注入
    MultiStorageConfig config = new MultiStorageConfig(databaseConfig); // 创建多存储配置对象，解析数据库配置中的多存储相关参数

    admins = new ArrayList<>(); // 初始化存储管理器列表
    Map<String, DistributedStorageAdmin> nameAdminMap = new HashMap<>(); // 创建存储名称到存储管理器的映射表
    config
        .getDatabasePropertiesMap()
        .forEach(
            (storageName, properties) -> { // 遍历配置中的每个存储实例
              StorageFactory factory = StorageFactory.create(properties); // 根据存储属性创建存储工厂
              DistributedStorageAdmin admin = factory.getStorageAdmin(); // 通过工厂获取存储管理器实例
              nameAdminMap.put(storageName, admin); // 将存储名称和管理器存入映射表
              admins.add(admin); // 将管理器添加到列表中
            });

    tableAdminMap = new HashMap<>(); // 初始化表名到管理器的映射表（已废弃）
    config
        .getTableStorageMap()
        .forEach((table, storageName) -> tableAdminMap.put(table, nameAdminMap.get(storageName))); // 根据配置建立表名到存储管理器的映射

    namespaceAdminMap = new HashMap<>(); // 初始化命名空间到管理器持有者的映射表
    config
        .getNamespaceStorageMap()
        .forEach(
            (namespace, storageName) -> // 遍历命名空间映射配置
                namespaceAdminMap.put(
                    namespace, new AdminHolder(storageName, nameAdminMap.get(storageName)))); // 创建管理器持有者并存入映射表

    defaultAdmin =
        new AdminHolder(config.getDefaultStorage(), nameAdminMap.get(config.getDefaultStorage())); // 根据默认存储名称创建默认管理器持有者
  }

  @VisibleForTesting
  MultiStorageAdmin(
      Map<String, DistributedStorageAdmin> tableAdminMap,
      Map<String, AdminHolder> namespaceAdminMap,
      AdminHolder defaultAdmin) { // 测试用构造函数，直接注入映射表和管理器持有者
    this.tableAdminMap = tableAdminMap; // 设置表名映射表
    this.namespaceAdminMap = namespaceAdminMap; // 设置命名空间映射表
    this.defaultAdmin = defaultAdmin; // 设置默认管理器持有者
    ImmutableSet.Builder<DistributedStorageAdmin> adminsSet = ImmutableSet.builder(); // 创建不可变集合构建器
    adminsSet.addAll(tableAdminMap.values()); // 添加所有表映射的管理器
    adminsSet.addAll(
        namespaceAdminMap.values().stream()
            .map(holder -> holder.admin)
            .collect(Collectors.toSet())); // 添加所有命名空间映射的管理器
    adminsSet.add(defaultAdmin.admin); // 添加默认管理器
    this.admins = adminsSet.build().asList(); // 构建不可变集合并转换为列表
  }

  @Override
  public void createNamespace(String namespace, Map<String, String> options)
      throws ExecutionException { // 创建命名空间，使用指定的选项
    getAdmin(namespace).createNamespace(namespace, options); // 根据命名空间获取对应的管理器并执行创建操作
  }

  @Override
  public void createNamespace(String namespace) throws ExecutionException { // 创建命名空间，不使用额外选项
    getAdmin(namespace).createNamespace(namespace); // 根据命名空间获取对应的管理器并执行创建操作
  }

  @Override
  public void createNamespace(String namespace, boolean ifNotExists) throws ExecutionException { // 创建命名空间，如果已存在则跳过
    getAdmin(namespace).createNamespace(namespace, ifNotExists); // 根据命名空间获取对应的管理器并执行创建操作
  }

  @Override
  public void createNamespace(String namespace, boolean ifNotExists, Map<String, String> options)
      throws ExecutionException { // 创建命名空间，支持条件判断和选项设置
    getAdmin(namespace).createNamespace(namespace, ifNotExists, options); // 根据命名空间获取对应的管理器并执行创建操作
  }

  @Override
  public void createTable(
      String namespace, String table, TableMetadata metadata, Map<String, String> options)
      throws ExecutionException { // 创建表，使用指定的元数据和选项
    getAdmin(namespace, table).createTable(namespace, table, metadata, options); // 根据命名空间和表名获取对应的管理器并执行创建操作
  }

  @Override
  public void createTable(String namespace, String table, TableMetadata metadata)
      throws ExecutionException { // 创建表，使用指定的元数据
    getAdmin(namespace, table).createTable(namespace, table, metadata); // 根据命名空间和表名获取对应的管理器并执行创建操作
  }

  @Override
  public void createTable(
      String namespace, String table, TableMetadata metadata, boolean ifNotExists)
      throws ExecutionException { // 创建表，如果已存在则跳过
    getAdmin(namespace, table).createTable(namespace, table, metadata, ifNotExists); // 根据命名空间和表名获取对应的管理器并执行创建操作
  }

  @Override
  public void createTable(
      String namespace,
      String table,
      TableMetadata metadata,
      boolean ifNotExists,
      Map<String, String> options)
      throws ExecutionException { // 创建表，支持条件判断和选项设置
    getAdmin(namespace, table).createTable(namespace, table, metadata, ifNotExists, options); // 根据命名空间和表名获取对应的管理器并执行创建操作
  }

  @Override
  public void dropTable(String namespace, String table) throws ExecutionException { // 删除表
    getAdmin(namespace, table).dropTable(namespace, table); // 根据命名空间和表名获取对应的管理器并执行删除操作
  }

  @Override
  public void dropNamespace(String namespace) throws ExecutionException { // 删除命名空间
    getAdmin(namespace).dropNamespace(namespace); // 根据命名空间获取对应的管理器并执行删除操作
  }

  @Override
  public void truncateTable(String namespace, String table) throws ExecutionException { // 清空表数据
    getAdmin(namespace, table).truncateTable(namespace, table); // 根据命名空间和表名获取对应的管理器并执行清空操作
  }

  @Override
  public void createIndex(
      String namespace, String table, String columnName, Map<String, String> options)
      throws ExecutionException { // 创建索引
    getAdmin(namespace, table).createIndex(namespace, table, columnName, options); // 根据命名空间和表名获取对应的管理器并执行创建索引操作
  }

  @Override
  public void dropIndex(String namespace, String table, String columnName)
      throws ExecutionException { // 删除索引
    getAdmin(namespace, table).dropIndex(namespace, table, columnName); // 根据命名空间和表名获取对应的管理器并执行删除索引操作
  }

  @Override
  public TableMetadata getTableMetadata(String namespace, String table) throws ExecutionException { // 获取表元数据
    return getAdmin(namespace, table).getTableMetadata(namespace, table); // 根据命名空间和表名获取对应的管理器并返回表元数据
  }

  @Override
  public Set<String> getNamespaceTableNames(String namespace) throws ExecutionException { // 获取命名空间下的所有表名
    return getAdmin(namespace).getNamespaceTableNames(namespace); // 根据命名空间获取对应的管理器并返回表名集合
  }

  @Override
  public boolean namespaceExists(String namespace) throws ExecutionException { // 检查命名空间是否存在
    return getAdmin(namespace).namespaceExists(namespace); // 根据命名空间获取对应的管理器并返回检查结果
  }

  @Override
  public void repairNamespace(String namespace, Map<String, String> options)
      throws ExecutionException { // 修复命名空间
    getAdmin(namespace).repairNamespace(namespace, options); // 根据命名空间获取对应的管理器并执行修复操作
  }

  @Override
  public void repairTable(
      String namespace, String table, TableMetadata metadata, Map<String, String> options)
      throws ExecutionException { // 修复表
    getAdmin(namespace, table).repairTable(namespace, table, metadata, options); // 根据命名空间和表名获取对应的管理器并执行修复操作
  }

  @Override
  public void addNewColumnToTable(
      String namespace, String table, String columnName, DataType columnType)
      throws ExecutionException { // 向表中添加新列
    getAdmin(namespace, table).addNewColumnToTable(namespace, table, columnName, columnType); // 根据命名空间和表名获取对应的管理器并执行添加列操作
  }

  @Override
  public void dropColumnFromTable(String namespace, String table, String columnName)
      throws ExecutionException { // 从表中删除列
    getAdmin(namespace, table).dropColumnFromTable(namespace, table, columnName); // 根据命名空间和表名获取对应的管理器并执行删除列操作
  }

  @Override
  public void renameColumn(
      String namespace, String table, String oldColumnName, String newColumnName)
      throws ExecutionException { // 重命名表中的列
    getAdmin(namespace, table).renameColumn(namespace, table, oldColumnName, newColumnName); // 根据命名空间和表名获取对应的管理器并执行重命名操作
  }

  @Override
  public void alterColumnType(
      String namespace, String table, String columnName, DataType newColumnType)
      throws ExecutionException { // 修改列的数据类型
    getAdmin(namespace, table).alterColumnType(namespace, table, columnName, newColumnType); // 根据命名空间和表名获取对应的管理器并执行修改操作
  }

  @Override
  public void renameTable(String namespace, String oldTableName, String newTableName)
      throws ExecutionException { // 重命名表
    getAdmin(namespace, oldTableName).renameTable(namespace, oldTableName, newTableName); // 根据命名空间和旧表名获取对应的管理器并执行重命名操作
  }

  @Override
  public void importTable(
      String namespace,
      String table,
      Map<String, String> options,
      Map<String, DataType> overrideColumnsType)
      throws ExecutionException { // 导入表
    getAdmin(namespace, table).importTable(namespace, table, options, overrideColumnsType); // 根据命名空间和表名获取对应的管理器并执行导入操作
  }

  @Override
  public Set<String> getNamespaceNames() throws ExecutionException { // 获取所有命名空间名称
    // Only return existing namespaces that are listed in the namespace mapping configuration or
    // when they belong to the default storage
    //
    // For example, if the storages contain the following namespaces :
    // - mysql : mysqlStorageAdmin.getNamespaceNames() = [ns1, ns2]
    // - cassandra : cassandraStorageAdmin.getNamespaceNames() = [ns3]
    // - cosmos : cosmosStorageAdmin.getNamespaceNames() = [ns4, ns5]
    // And the default storage is cosmos :
    // - scalar.db.multi_storage.default_storage=cosmos
    // And the namespace mapping set in the configuration is :
    // - scalar.db.multi_storage.namespace_mapping=ns1:mysql,ns2:cassandra,ns3:cassandra
    //
    // Then multiStorageAdmin.getNamespaceNames() = [ns1, ns3, ns4, ns5]
    // The reasoning is:
    // - ns1 is present in the mysql storage and listed in the mapping belonging to mysql
    //     => returned
    // - ns2 is present in the mysql storage but listed in the mapping belonging to cassandra
    //     => not returned
    // - ns3 is present in the cassandra storage and listed in the mapping belonging to cassandra
    //     => returned
    // - ns4 and ns5 are in the default storage (cosmos)
    //     => returned
    Set<String> namespaceNames = new HashSet<>(defaultAdmin.admin.getNamespaceNames()); // 首先获取默认存储中的所有命名空间

    Set<DistributedStorageAdmin> adminsWithoutDefaultAdmin =
        namespaceAdminMap.values().stream().map(holder -> holder.admin).collect(Collectors.toSet()); // 获取所有非默认的存储管理器
    adminsWithoutDefaultAdmin.remove(defaultAdmin.admin); // 从集合中移除默认管理器

    for (DistributedStorageAdmin admin : adminsWithoutDefaultAdmin) { // 遍历每个非默认存储管理器
      Set<String> existingNamespaces = admin.getNamespaceNames(); // 获取该存储中的所有命名空间
      // Filter out namespace not in the mapping
      for (String existingNamespace : existingNamespaces) { // 遍历每个存在的命名空间
        AdminHolder holder = namespaceAdminMap.get(existingNamespace); // 查找该命名空间的映射配置
        if (holder != null && admin.equals(holder.admin)) { // 如果映射存在且属于当前管理器
          namespaceNames.add(existingNamespace); // 将该命名空间添加到结果集合中
        }
      }
    }

    return namespaceNames; // 返回符合条件的命名空间集合
  }

  @Override
  public void upgrade(Map<String, String> options) throws ExecutionException { // 升级所有存储
    for (AdminHolder admin : namespaceAdminMap.values()) { // 遍历所有命名空间映射的管理器持有者
      admin.admin.upgrade(options); // 执行升级操作
    }
  }

  @Override
  public StorageInfo getStorageInfo(String namespace) throws ExecutionException { // 获取存储信息
    try {
      AdminHolder holder = getAdminHolder(namespace); // 获取命名空间对应的管理器持有者
      StorageInfo storageInfo = holder.admin.getStorageInfo(namespace); // 从管理器获取存储信息
      return new StorageInfoImpl(
          holder.storageName,
          storageInfo.getMutationAtomicityUnit(),
          storageInfo.getMaxAtomicMutationsCount(),
          storageInfo.isConsistentVirtualTableReadGuaranteed()); // 包装存储信息并返回，包含存储名称
    } catch (RuntimeException e) { // 捕获运行时异常
      if (e.getCause() instanceof ExecutionException) { // 如果原因是执行异常
        throw (ExecutionException) e.getCause(); // 抛出执行异常
      }
      throw e; // 否则重新抛出原异常
    }
  }

  @Override
  public void createVirtualTable(
      String namespace,
      String table,
      String leftSourceNamespace,
      String leftSourceTable,
      String rightSourceNamespace,
      String rightSourceTable,
      VirtualTableJoinType joinType,
      Map<String, String> options)
      throws ExecutionException { // 创建虚拟表
    StorageInfo storageInfo = getStorageInfo(namespace); // 获取虚拟表所在存储的信息
    StorageInfo storageInfoForLeftSourceNamespace = getStorageInfo(leftSourceNamespace); // 获取左源表所在存储的信息
    StorageInfo storageInfoForRightSourceNamespace = getStorageInfo(rightSourceNamespace); // 获取右源表所在存储的信息
    if (!storageInfo.getStorageName().equals(storageInfoForLeftSourceNamespace.getStorageName())) { // 检查虚拟表和左源表是否在同一存储
      throw new IllegalArgumentException(
          CoreError.VIRTUAL_TABLE_IN_DIFFERENT_STORAGE_FROM_SOURCE_TABLES.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table),
              ScalarDbUtils.getFullTableName(leftSourceNamespace, leftSourceTable),
              ScalarDbUtils.getFullTableName(rightSourceNamespace, rightSourceTable))); // 抛出异常：虚拟表与源表不在同一存储
    }
    if (!storageInfoForLeftSourceNamespace
        .getStorageName()
        .equals(storageInfoForRightSourceNamespace.getStorageName())) { // 检查左源表和右源表是否在同一存储
      throw new IllegalArgumentException(
          CoreError.VIRTUAL_TABLE_SOURCE_TABLES_IN_DIFFERENT_STORAGES.buildMessage(
              ScalarDbUtils.getFullTableName(leftSourceNamespace, leftSourceTable),
              ScalarDbUtils.getFullTableName(rightSourceNamespace, rightSourceTable))); // 抛出异常：源表不在同一存储
    }

    getAdmin(namespace)
        .createVirtualTable(
            namespace,
            table,
            leftSourceNamespace,
            leftSourceTable,
            rightSourceNamespace,
            rightSourceTable,
            joinType,
            options); // 调用对应管理器创建虚拟表
  }

  @Override
  public Optional<VirtualTableInfo> getVirtualTableInfo(String namespace, String table)
      throws ExecutionException { // 获取虚拟表信息
    return getAdmin(namespace, table).getVirtualTableInfo(namespace, table); // 根据命名空间和表名获取对应的管理器并返回虚拟表信息
  }

  private AdminHolder getAdminHolder(String namespace) { // 根据命名空间获取管理器持有者
    AdminHolder adminHolder = namespaceAdminMap.get(namespace); // 从命名空间映射表中查找
    if (adminHolder != null) { // 如果找到
      return adminHolder; // 返回找到的管理器持有者
    }
    return defaultAdmin; // 否则返回默认管理器持有者
  }

  private DistributedStorageAdmin getAdmin(String namespace) { // 根据命名空间获取存储管理器
    return getAdminHolder(namespace).admin; // 获取管理器持有者并返回其中的管理器
  }

  private DistributedStorageAdmin getAdmin(String namespace, String table) { // 根据命名空间和表名获取存储管理器
    String fullTaleName = namespace + "." + table; // 构建完整表名
    DistributedStorageAdmin admin = tableAdminMap.get(fullTaleName); // 从表名映射表中查找
    if (admin != null) { // 如果找到
      return admin; // 返回找到的管理器
    }
    return getAdmin(namespace); // 否则根据命名空间查找
  }

  @Override
  public void close() { // 关闭所有存储管理器
    for (DistributedStorageAdmin admin : admins) { // 遍历所有管理器
      admin.close(); // 关闭每个管理器
    }
  }

  @VisibleForTesting
  static class AdminHolder { // 管理器持有者内部类，用于包装存储名称和管理器实例
    private final String storageName; // 存储名称
    private final DistributedStorageAdmin admin; // 存储管理器实例

    AdminHolder(String storageName, DistributedStorageAdmin admin) { // 构造函数
      this.storageName = storageName; // 设置存储名称
      this.admin = admin; // 设置管理器实例
    }
  }
}