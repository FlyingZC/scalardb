package com.scalar.db.transaction.consensuscommit; // 共识提交事务管理包，包含基于共识提交协议的分布式事务实现

import static com.scalar.db.transaction.consensuscommit.ConsensusCommitUtils.buildTransactionTableMetadata; // 静态导入：构建事务表元数据的工具方法
import static com.scalar.db.transaction.consensuscommit.ConsensusCommitUtils.getBeforeImageColumnName; // 静态导入：获取前置镜像列名的工具方法
import static com.scalar.db.transaction.consensuscommit.ConsensusCommitUtils.getNonPrimaryKeyColumns; // 静态导入：获取非主键列的工具方法
import static com.scalar.db.transaction.consensuscommit.ConsensusCommitUtils.removeTransactionMetaColumns; // 静态导入：移除事务元数据列的工具方法

import com.google.common.annotations.VisibleForTesting; // Google注解：标记测试可见的方法或构造函数
import com.google.common.collect.ImmutableList; // Google不可变列表集合类
import com.google.inject.Inject; // Google依赖注入注解
import com.scalar.db.api.DistributedStorageAdmin; // 分布式存储管理接口
import com.scalar.db.api.DistributedTransactionAdmin; // 分布式事务管理接口
import com.scalar.db.api.StorageInfo; // 存储信息类，包含存储引擎的特性和能力
import com.scalar.db.api.TableMetadata; // 表元数据接口，描述表的结构信息
import com.scalar.db.api.VirtualTableJoinType; // 虚拟表连接类型枚举
import com.scalar.db.common.CoreError; // 核心错误定义类，用于构建标准化错误消息
import com.scalar.db.config.DatabaseConfig; // 数据库配置类
import com.scalar.db.exception.storage.ExecutionException; // 存储执行异常基类
import com.scalar.db.io.DataType; // 数据类型枚举
import com.scalar.db.service.StorageFactory; // 存储服务工厂类
import com.scalar.db.util.ScalarDbUtils; // ScalarDB通用工具类
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // FindBugs注解：抑制特定的Bug检查警告
import java.util.Collections; // Java集合工具类
import java.util.HashSet; // Java哈希集合类
import java.util.List; // Java列表接口
import java.util.Map; // Java映射接口
import java.util.Set; // Java集合接口
import java.util.stream.Collectors; // Java流式处理收集器工具类
import javax.annotation.concurrent.ThreadSafe; // 线程安全注解，标记类为线程安全的

@ThreadSafe // 声明该类是线程安全的，可以在多线程环境下安全使用
public class ConsensusCommitAdmin implements DistributedTransactionAdmin { // 共识提交事务管理类，实现分布式事务管理接口，负责管理基于共识提交协议的事务表和协调器表

  public static final String TRANSACTION_METADATA_DECOUPLING = "transaction-metadata-decoupling"; // 配置键：启用事务元数据解耦模式的标志

  private static final String TRANSACTION_METADATA_DECOUPLING_DATA_TABLE_SUFFIX = "_data"; // 事务元数据解耦模式下数据表后缀
  private static final String TRANSACTION_METADATA_DECOUPLING_METADATA_TABLE_SUFFIX = // 事务元数据解耦模式下元数据表后缀
      "_tx_metadata";
  private static final String TRANSACTION_METADATA_DECOUPLING_IMPORTED_TABLE_SUFFIX = // 事务元数据解耦模式下导入表后缀
      "_scalardb";

  private final DistributedStorageAdmin admin; // 底层分布式存储管理器，用于执行实际的存储操作
  private final String coordinatorNamespace; // 协调器命名空间名称，用于存储事务协调器表
  private final boolean isIncludeMetadataEnabled; // 是否启用包含元数据模式的标志，影响表元数据的返回方式

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：允许暴露可变的外部引用
  @Inject // 使用依赖注入构造对象
  public ConsensusCommitAdmin(DistributedStorageAdmin admin, DatabaseConfig databaseConfig) { // 构造函数：通过依赖注入创建管理器，接收存储管理器和数据库配置
    this.admin = admin; // 保存底层存储管理器引用
    ConsensusCommitConfig config = new ConsensusCommitConfig(databaseConfig); // 根据数据库配置创建共识提交配置对象
    coordinatorNamespace = config.getCoordinatorNamespace().orElse(Coordinator.NAMESPACE); // 获取协调器命名空间，默认使用Coordinator.NAMESPACE
    isIncludeMetadataEnabled = config.isIncludeMetadataEnabled(); // 获取是否启用包含元数据模式的配置
  }

  public ConsensusCommitAdmin(DatabaseConfig databaseConfig) { // 构造函数：直接使用数据库配置创建管理器，内部会创建存储工厂
    StorageFactory storageFactory = StorageFactory.create(databaseConfig.getProperties()); // 根据配置属性创建存储工厂
    admin = storageFactory.getStorageAdmin(); // 从存储工厂获取存储管理器实例

    ConsensusCommitConfig config = new ConsensusCommitConfig(databaseConfig); // 根据数据库配置创建共识提交配置对象
    coordinatorNamespace = config.getCoordinatorNamespace().orElse(Coordinator.NAMESPACE); // 获取协调器命名空间，默认使用Coordinator.NAMESPACE
    isIncludeMetadataEnabled = config.isIncludeMetadataEnabled(); // 获取是否启用包含元数据模式的配置
  }

  @VisibleForTesting // 标记为测试可见，允许测试类直接调用此构造函数
  ConsensusCommitAdmin( // 测试构造函数：接收存储管理器、配置和元数据包含标志，用于单元测试
      DistributedStorageAdmin admin, // 底层存储管理器
      ConsensusCommitConfig config, // 共识提交配置对象
      boolean isIncludeMetadataEnabled) { // 是否启用包含元数据模式
    this.admin = admin; // 保存底层存储管理器引用
    coordinatorNamespace = config.getCoordinatorNamespace().orElse(Coordinator.NAMESPACE); // 获取协调器命名空间，默认使用Coordinator.NAMESPACE
    this.isIncludeMetadataEnabled = isIncludeMetadataEnabled; // 保存元数据包含标志
  }

  @Override // 实现接口方法
  public void createCoordinatorTables(Map<String, String> options) throws ExecutionException { // 创建协调器表，用于管理分布式事务的协调信息
    if (coordinatorTablesExist()) { // 检查协调器表是否已存在
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.CONSENSUS_COMMIT_COORDINATOR_TABLES_ALREADY_EXIST.buildMessage()); // 构建协调器表已存在的错误消息
    }

    admin.createNamespace(coordinatorNamespace, options); // 创建协调器命名空间
    admin.createTable(coordinatorNamespace, Coordinator.TABLE, Coordinator.TABLE_METADATA, options); // 在协调器命名空间中创建协调器表
  }

  @Override // 实现接口方法
  public void dropCoordinatorTables() throws ExecutionException { // 删除协调器表
    if (!coordinatorTablesExist()) { // 检查协调器表是否存在
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.CONSENSUS_COMMIT_COORDINATOR_TABLES_NOT_FOUND.buildMessage()); // 构建协调器表不存在的错误消息
    }

    admin.dropTable(coordinatorNamespace, Coordinator.TABLE); // 删除协调器表
    admin.dropNamespace(coordinatorNamespace); // 删除协调器命名空间
  }

  @Override // 实现接口方法
  public void truncateCoordinatorTables() throws ExecutionException { // 清空协调器表数据，保留表结构
    if (!coordinatorTablesExist()) { // 检查协调器表是否存在
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.CONSENSUS_COMMIT_COORDINATOR_TABLES_NOT_FOUND.buildMessage()); // 构建协调器表不存在的错误消息
    }

    admin.truncateTable(coordinatorNamespace, Coordinator.TABLE); // 清空协调器表的所有数据
  }

  @Override // 实现接口方法
  public boolean coordinatorTablesExist() throws ExecutionException { // 检查协调器表是否存在
    return admin.tableExists(coordinatorNamespace, Coordinator.TABLE); // 委托给底层存储管理器检查表是否存在
  }

  @Override // 实现接口方法
  public void createNamespace(String namespace, Map<String, String> options) // 创建命名空间
      throws ExecutionException { // 可能抛出存储执行异常
    checkNamespace(namespace); // 检查命名空间是否合法（不能是协调器命名空间）

    admin.createNamespace(namespace, options); // 委托给底层存储管理器创建命名空间
  }

  @Override // 实现接口方法
  public void createTable( // 创建表
      String namespace, String table, TableMetadata metadata, Map<String, String> options) // 参数：命名空间、表名、元数据、选项
      throws ExecutionException { // 可能抛出存储执行异常
    checkNamespace(namespace); // 检查命名空间是否合法（不能是协调器命名空间）

    if (isTransactionMetadataDecouplingEnabled(options)) { // 检查是否启用了事务元数据解耦模式
      // For transaction metadata decoupling mode // 事务元数据解耦模式处理逻辑

      throwIfTransactionMetadataDecouplingUnsupported(namespace); // 检查存储是否支持事务元数据解耦

      String dataTableName = table + TRANSACTION_METADATA_DECOUPLING_DATA_TABLE_SUFFIX; // 构建数据表名称（添加_data后缀）
      String txMetadataTableName = table + TRANSACTION_METADATA_DECOUPLING_METADATA_TABLE_SUFFIX; // 构建事务元数据表名称（添加_tx_metadata后缀）

      if (admin.tableExists(namespace, dataTableName)) { // 检查数据表是否已存在
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.TABLE_ALREADY_EXISTS.buildMessage( // 构建表已存在的错误消息
                ScalarDbUtils.getFullTableName(namespace, dataTableName))); // 获取完整表名
      }
      if (admin.tableExists(namespace, txMetadataTableName)) { // 检查事务元数据表是否已存在
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.TABLE_ALREADY_EXISTS.buildMessage( // 构建表已存在的错误消息
                ScalarDbUtils.getFullTableName(namespace, txMetadataTableName))); // 获取完整表名
      }

      // Create a data table // 创建数据表
      admin.createTable(namespace, dataTableName, metadata, options); // 使用原始元数据创建数据表

      // Create a transaction metadata table // 创建事务元数据表
      admin.createTable( // 创建事务元数据表
          namespace, // 命名空间
          txMetadataTableName, // 事务元数据表名
          ConsensusCommitUtils.buildTransactionMetadataTableMetadata(metadata), // 构建事务元数据表的元数据
          options); // 创建选项

      // Create a virtual table based on the data table and the transaction metadata table // 基于数据表和事务元数据表创建虚拟表
      admin.createVirtualTable( // 创建虚拟表
          namespace, // 虚拟表命名空间
          table, // 虚拟表名
          namespace, // 左表命名空间（数据表）
          dataTableName, // 左表名（数据表）
          namespace, // 右表命名空间（事务元数据表）
          txMetadataTableName, // 右表名（事务元数据表）
          VirtualTableJoinType.INNER, // 使用内连接
          options); // 创建选项
      return; // 返回，完成事务元数据解耦模式下的表创建
    }

    admin.createTable(namespace, table, buildTransactionTableMetadata(metadata), options); // 常规模式：创建包含事务元数据列的表
  }

  @Override // 实现接口方法
  public void dropTable(String namespace, String table) throws ExecutionException { // 删除表
    checkNamespace(namespace); // 检查命名空间是否合法（不能是协调器命名空间）

    if (admin.getVirtualTableInfo(namespace, table).isPresent()) { // 检查是否是虚拟表（事务元数据解耦模式）
      // For transaction metadata decoupling tables // 事务元数据解耦表的处理逻辑

      // Drop a virtual table // 删除虚拟表
      admin.dropTable(namespace, table); // 删除虚拟表

      if (table.endsWith(TRANSACTION_METADATA_DECOUPLING_IMPORTED_TABLE_SUFFIX)) { // 检查是否是导入的表
        // For imported tables // 导入表的处理逻辑

        String originalTableName = // 获取原始表名（移除_scalardb后缀）
            table.substring(
                0, table.length() - TRANSACTION_METADATA_DECOUPLING_IMPORTED_TABLE_SUFFIX.length());

        // Drop the original data table and the transaction metadata table // 删除原始数据表和事务元数据表
        admin.dropTable(namespace, originalTableName); // 删除原始数据表
        admin.dropTable( // 删除事务元数据表
            namespace, originalTableName + TRANSACTION_METADATA_DECOUPLING_METADATA_TABLE_SUFFIX); // 构建事务元数据表名
        return; // 返回，完成导入表的删除
      } else { // 非导入表（正常创建的表）
        // For created tables // 创建表的处理逻辑

        // Drop the data table and the transaction metadata table // 删除数据表和事务元数据表
        admin.dropTable(namespace, table + TRANSACTION_METADATA_DECOUPLING_DATA_TABLE_SUFFIX); // 删除数据表
        admin.dropTable(namespace, table + TRANSACTION_METADATA_DECOUPLING_METADATA_TABLE_SUFFIX); // 删除事务元数据表
      }
      return; // 返回，完成事务元数据解耦表的删除
    }

    // For normal tables // 常规表的处理逻辑
    admin.dropTable(namespace, table); // 删除常规表
  }

  @Override // 实现接口方法
  public void dropNamespace(String namespace) throws ExecutionException { // 删除命名空间
    checkNamespace(namespace); // 检查命名空间是否合法（不能是协调器命名空间）

    admin.dropNamespace(namespace); // 委托给底层存储管理器删除命名空间
  }

  @Override // 实现接口方法
  public void truncateTable(String namespace, String table) throws ExecutionException { // 清空表数据，保留表结构
    checkNamespace(namespace); // 检查命名空间是否合法（不能是协调器命名空间）

    admin.truncateTable(namespace, table); // 委托给底层存储管理器清空表数据
  }

  @Override // 实现接口方法
  public void createIndex( // 创建索引
      String namespace, String table, String columnName, Map<String, String> options) // 参数：命名空间、表名、列名、选项
      throws ExecutionException { // 可能抛出存储执行异常
    checkNamespace(namespace); // 检查命名空间是否合法（不能是协调器命名空间）

    admin.createIndex(namespace, table, columnName, options); // 委托给底层存储管理器创建索引
  }

  @Override // 实现接口方法
  public void dropIndex(String namespace, String table, String columnName) // 删除索引
      throws ExecutionException { // 可能抛出存储执行异常
    checkNamespace(namespace); // 检查命名空间是否合法（不能是协调器命名空间）

    admin.dropIndex(namespace, table, columnName); // 委托给底层存储管理器删除索引
  }

  @Override // 实现接口方法
  public TableMetadata getTableMetadata(String namespace, String table) throws ExecutionException { // 获取表元数据
    if (namespace.equals(coordinatorNamespace)) { // 检查是否是协调器命名空间
      return null; // 协调器命名空间不暴露表元数据，返回null
    }

    TableMetadata metadata = admin.getTableMetadata(namespace, table); // 从底层存储管理器获取表元数据
    if (metadata == null) { // 检查元数据是否为空
      return null; // 表不存在，返回null
    }
    if (!ConsensusCommitUtils.isTransactionTableMetadata(metadata)) { // 检查是否是事务表元数据
      return null; // 非事务表，返回null
    }
    if (isIncludeMetadataEnabled) { // 检查是否启用包含元数据模式
      return metadata; // 返回包含事务元数据列的完整元数据
    }
    return removeTransactionMetaColumns(metadata); // 移除事务元数据列后返回，对外隐藏内部实现细节
  }

  @Override // 实现接口方法
  public Set<String> getNamespaceTableNames(String namespace) throws ExecutionException { // 获取命名空间中的所有事务表名
    if (namespace.equals(coordinatorNamespace)) { // 检查是否是协调器命名空间
      return Collections.emptySet(); // 协调器命名空间不暴露表，返回空集合
    }

    Set<String> tables = new HashSet<>(); // 创建表名集合
    for (String table : admin.getNamespaceTableNames(namespace)) { // 遍历命名空间中的所有表
      // Remove non transaction table // 过滤掉非事务表
      if (getTableMetadata(namespace, table) != null) { // 检查是否是事务表
        tables.add(table); // 添加到结果集合
      }
    }

    return tables; // 返回事务表名集合
  }

  @Override // 实现接口方法
  public boolean namespaceExists(String namespace) throws ExecutionException { // 检查命名空间是否存在
    if (namespace.equals(coordinatorNamespace)) { // 检查是否是协调器命名空间
      return false; // 协调器命名空间对外不可见，返回false
    }

    return admin.namespaceExists(namespace); // 委托给底层存储管理器检查命名空间是否存在
  }

  @Override // 实现接口方法
  public void repairNamespace(String namespace, Map<String, String> options) // 修复命名空间（用于存储引擎的schema修复）
      throws ExecutionException { // 可能抛出存储执行异常
    checkNamespace(namespace); // 检查命名空间是否合法（不能是协调器命名空间）

    admin.repairNamespace(namespace, options); // 委托给底层存储管理器修复命名空间
  }

  @Override // 实现接口方法
  public void repairTable( // 修复表（用于存储引擎的schema修复）
      String namespace, String table, TableMetadata metadata, Map<String, String> options) // 参数：命名空间、表名、元数据、选项
      throws ExecutionException { // 可能抛出存储执行异常
    checkNamespace(namespace); // 检查命名空间是否合法（不能是协调器命名空间）
    throwIfTransactionMetadataDecouplingApplied(namespace, table, "repairTable()"); // 检查是否应用了事务元数据解耦，不支持修复

    admin.repairTable(namespace, table, buildTransactionTableMetadata(metadata), options); // 委托给底层存储管理器修复表，使用事务表元数据
  }

  @Override // 实现接口方法
  public void repairCoordinatorTables(Map<String, String> options) throws ExecutionException { // 修复协调器表
    admin.repairNamespace(coordinatorNamespace, options); // 修复协调器命名空间
    admin.repairTable(coordinatorNamespace, Coordinator.TABLE, Coordinator.TABLE_METADATA, options); // 修复协调器表
  }

  @Override // 实现接口方法
  public void addNewColumnToTable( // 向表添加新列
      String namespace, String table, String columnName, DataType columnType) // 参数：命名空间、表名、列名、列类型
      throws ExecutionException { // 可能抛出存储执行异常
    checkNamespace(namespace); // 检查命名空间是否合法（不能是协调器命名空间）
    throwIfTransactionMetadataDecouplingApplied(namespace, table, "addNewColumnToTable()"); // 检查是否应用了事务元数据解耦，不支持添加列

    TableMetadata tableMetadata = getTableMetadata(namespace, table); // 获取表元数据
    if (tableMetadata == null) { // 检查表是否存在
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.TABLE_NOT_FOUND.buildMessage(ScalarDbUtils.getFullTableName(namespace, table))); // 构建表不存在的错误消息
    }
    String beforeColumnName = getBeforeImageColumnName(columnName, tableMetadata); // 获取前置镜像列名（用于存储修改前的值）

    admin.addNewColumnToTable(namespace, table, columnName, columnType); // 添加新列
    admin.addNewColumnToTable(namespace, table, beforeColumnName, columnType); // 添加前置镜像列
  }

  @Override // 实现接口方法
  public void dropColumnFromTable(String namespace, String table, String columnName) // 从表删除列
      throws ExecutionException { // 可能抛出存储执行异常
    checkNamespace(namespace); // 检查命名空间是否合法（不能是协调器命名空间）
    throwIfTransactionMetadataDecouplingApplied(namespace, table, "dropColumnFromTable()"); // 检查是否应用了事务元数据解耦，不支持删除列

    TableMetadata tableMetadata = getTableMetadata(namespace, table); // 获取表元数据
    if (tableMetadata == null) { // 检查表是否存在
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.TABLE_NOT_FOUND.buildMessage(ScalarDbUtils.getFullTableName(namespace, table))); // 构建表不存在的错误消息
    }
    String beforeColumnName = getBeforeImageColumnName(columnName, tableMetadata); // 获取前置镜像列名

    admin.dropColumnFromTable(namespace, table, columnName); // 删除列
    admin.dropColumnFromTable(namespace, table, beforeColumnName); // 删除前置镜像列
  }

  @Override // 实现接口方法
  public void renameColumn( // 重命名列
      String namespace, String table, String oldColumnName, String newColumnName) // 参数：命名空间、表名、旧列名、新列名
      throws ExecutionException { // 可能抛出存储执行异常
    checkNamespace(namespace); // 检查命名空间是否合法（不能是协调器命名空间）
    throwIfTransactionMetadataDecouplingApplied(namespace, table, "renameColumn()"); // 检查是否应用了事务元数据解耦，不支持重命名列

    TableMetadata tableMetadata = getTableMetadata(namespace, table); // 获取表元数据
    if (tableMetadata == null) { // 检查表是否存在
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.TABLE_NOT_FOUND.buildMessage(ScalarDbUtils.getFullTableName(namespace, table))); // 构建表不存在的错误消息
    }
    if (tableMetadata.getPartitionKeyNames().contains(oldColumnName) // 检查是否是分区键
        || tableMetadata.getClusteringKeyNames().contains(oldColumnName)) { // 检查是否是聚簇键
      admin.renameColumn(namespace, table, oldColumnName, newColumnName); // 主键列不需要前置镜像，直接重命名
    } else { // 非主键列
      String oldBeforeColumnName = getBeforeImageColumnName(oldColumnName, tableMetadata); // 获取旧前置镜像列名
      String newBeforeColumnName = getBeforeImageColumnName(newColumnName, tableMetadata); // 获取新前置镜像列名

      admin.renameColumn(namespace, table, oldColumnName, newColumnName); // 重命名列
      admin.renameColumn(namespace, table, oldBeforeColumnName, newBeforeColumnName); // 重命名前置镜像列
    }
  }

  @Override // 实现接口方法
  public void alterColumnType( // 修改列类型
      String namespace, String table, String columnName, DataType newColumnType) // 参数：命名空间、表名、列名、新列类型
      throws ExecutionException { // 可能抛出存储执行异常
    checkNamespace(namespace); // 检查命名空间是否合法（不能是协调器命名空间）
    throwIfTransactionMetadataDecouplingApplied(namespace, table, "alterColumnType()"); // 检查是否应用了事务元数据解耦，不支持修改列类型

    TableMetadata tableMetadata = getTableMetadata(namespace, table); // 获取表元数据
    if (tableMetadata == null) { // 检查表是否存在
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.TABLE_NOT_FOUND.buildMessage(ScalarDbUtils.getFullTableName(namespace, table))); // 构建表不存在的错误消息
    }
    if (tableMetadata.getPartitionKeyNames().contains(columnName) // 检查是否是分区键
        || tableMetadata.getClusteringKeyNames().contains(columnName)) { // 检查是否是聚簇键
      admin.alterColumnType(namespace, table, columnName, newColumnType); // 主键列不需要前置镜像，直接修改类型
    } else { // 非主键列
      String beforeColumnName = getBeforeImageColumnName(columnName, tableMetadata); // 获取前置镜像列名

      admin.alterColumnType(namespace, table, columnName, newColumnType); // 修改列类型
      admin.alterColumnType(namespace, table, beforeColumnName, newColumnType); // 修改前置镜像列类型
    }
  }

  @Override // 实现接口方法
  public void renameTable(String namespace, String oldTableName, String newTableName) // 重命名表
      throws ExecutionException { // 可能抛出存储执行异常
    checkNamespace(namespace); // 检查命名空间是否合法（不能是协调器命名空间）
    throwIfTransactionMetadataDecouplingApplied(namespace, oldTableName, "renameTable()"); // 检查是否应用了事务元数据解耦，不支持重命名表

    admin.renameTable(namespace, oldTableName, newTableName); // 委托给底层存储管理器重命名表
  }

  @Override // 实现接口方法
  public Set<String> getNamespaceNames() throws ExecutionException { // 获取所有命名空间名称（排除协调器命名空间）
    return admin.getNamespaceNames().stream() // 获取所有命名空间并转换为流
        .filter(namespace -> !namespace.equals(coordinatorNamespace)) // 过滤掉协调器命名空间
        .collect(Collectors.toSet()); // 收集为Set集合返回
  }

  @Override // 实现接口方法
  public void importTable( // 导入表（将现有表导入为事务表）
      String namespace, // 命名空间
      String table, // 表名
      Map<String, String> options, // 选项
      Map<String, DataType> overrideColumnsType) // 覆盖列类型映射
      throws ExecutionException { // 可能抛出存储执行异常
    checkNamespace(namespace); // 检查命名空间是否合法（不能是协调器命名空间）

    if (isTransactionMetadataDecouplingEnabled(options)) { // 检查是否启用了事务元数据解耦模式
      // For transaction metadata decoupling mode // 事务元数据解耦模式处理逻辑

      throwIfTransactionMetadataDecouplingUnsupported(namespace); // 检查存储是否支持事务元数据解耦

      String importedTableName = table + TRANSACTION_METADATA_DECOUPLING_IMPORTED_TABLE_SUFFIX; // 构建导入表名（添加_scalardb后缀）
      String txMetadataTableName = table + TRANSACTION_METADATA_DECOUPLING_METADATA_TABLE_SUFFIX; // 构建事务元数据表名

      if (admin.tableExists(namespace, txMetadataTableName)) { // 检查事务元数据表是否已存在
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.TABLE_ALREADY_EXISTS.buildMessage( // 构建表已存在的错误消息
                ScalarDbUtils.getFullTableName(namespace, txMetadataTableName))); // 获取完整表名
      }
      if (admin.tableExists(namespace, importedTableName)) { // 检查导入表是否已存在
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.TABLE_ALREADY_EXISTS.buildMessage( // 构建表已存在的错误消息
                ScalarDbUtils.getFullTableName(namespace, importedTableName))); // 获取完整表名
      }

      // import the original table as a data table // 将原始表作为数据表导入
      admin.importTable(namespace, table, options, overrideColumnsType); // 委托给底层存储管理器导入表

      TableMetadata dataTableMetadata = admin.getTableMetadata(namespace, table); // 获取数据表元数据
      assert dataTableMetadata != null; // 断言元数据不为空

      // create a transaction metadata table // 创建事务元数据表
      admin.createTable( // 创建事务元数据表
          namespace, // 命名空间
          txMetadataTableName, // 事务元数据表名
          ConsensusCommitUtils.buildTransactionMetadataTableMetadata(dataTableMetadata), // 构建事务元数据表的元数据
          options); // 创建选项

      // create a virtual table based on the data table and the transaction metadata table // 基于数据表和事务元数据表创建虚拟表
      admin.createVirtualTable( // 创建虚拟表
          namespace, // 虚拟表命名空间
          importedTableName, // 虚拟表名
          namespace, // 左表命名空间（数据表）
          table, // 左表名（数据表）
          namespace, // 右表命名空间（事务元数据表）
          txMetadataTableName, // 右表名（事务元数据表）
          VirtualTableJoinType.LEFT_OUTER, // 使用左外连接（确保数据表的所有行都能返回）
          options); // 创建选项
      return; // 返回，完成事务元数据解耦模式下的表导入
    }

    // import the original table // 常规模式：导入原始表
    admin.importTable(namespace, table, options, overrideColumnsType); // 委托给底层存储管理器导入表

    TableMetadata tableMetadata = admin.getTableMetadata(namespace, table); // 获取表元数据
    assert tableMetadata != null; // 断言元数据不为空

    // add transaction metadata columns // 添加事务元数据列
    for (Map.Entry<String, DataType> entry : // 遍历事务元数据列定义
        ConsensusCommitUtils.getTransactionMetaColumns().entrySet()) { // 获取事务元数据列集合
      admin.addNewColumnToTable(namespace, table, entry.getKey(), entry.getValue()); // 添加事务元数据列
    }

    // add before image columns // 添加前置镜像列
    Set<String> nonPrimaryKeyColumns = getNonPrimaryKeyColumns(tableMetadata); // 获取所有非主键列
    for (String columnName : nonPrimaryKeyColumns) { // 遍历非主键列
      String beforeColumnName = getBeforeImageColumnName(columnName, tableMetadata); // 获取前置镜像列名
      DataType columnType = tableMetadata.getColumnDataType(columnName); // 获取列数据类型
      admin.addNewColumnToTable(namespace, table, beforeColumnName, columnType); // 添加前置镜像列
    }
  }

  @Override // 实现接口方法
  public void upgrade(Map<String, String> options) throws ExecutionException { // 升级schema（用于版本升级）
    admin.upgrade(options); // 委托给底层存储管理器执行升级

    upgradeCoordinatorTable(); // 升级协调器表
  }

  private void upgradeCoordinatorTable() throws ExecutionException { // 升级协调器表（添加新列）
    TableMetadata currentMetadata = admin.getTableMetadata(coordinatorNamespace, Coordinator.TABLE); // 获取当前协调器表元数据
    if (currentMetadata == null) { // 检查表是否存在
      return; // 表不存在，无需升级
    }
    // These columns were recently added. Therefore, it's possible Coordinator tables created // 这些列是最近添加的，早期创建的协调器表可能没有这些列
    // earlier don't have these columns. // 因此需要检查并添加缺失的列
    List<String> potentialMissingColumnNames = ImmutableList.of(Attribute.CHILD_IDS); // 可能缺失的列名列表（子事务ID列）

    // Verify the potentially missing columns. // 验证可能缺失的列
    for (String columnName : potentialMissingColumnNames) { // 遍历可能缺失的列
      if (currentMetadata.getColumnNames().contains(columnName)) { // 检查列是否已存在
        continue; // 列已存在，跳过
      }
      // The `upgrade` command doesn't migrate key columns. // upgrade命令不支持迁移键列
      if (Coordinator.TABLE_METADATA.getPartitionKeyNames().contains(columnName) // 检查是否是分区键
          || Coordinator.TABLE_METADATA.getClusteringKeyNames().contains(columnName) // 检查是否是聚簇键
          || Coordinator.TABLE_METADATA.getSecondaryIndexNames().contains(columnName)) { // 检查是否是二级索引
        // In practice, this currently doesn't happen. Special handling would be needed if we add // 实际上目前不会发生这种情况，如果未来在协调器表元数据中添加键列，需要特殊处理
        // a key column in the Coordinator table metadata in the future. // 因为键列无法通过upgrade命令迁移
        throw new IllegalStateException( // 抛出非法状态异常
            String.format( // 格式化错误消息
                "Failed to upgrade the Coordinator table schema. Key columns can't be migrated. Column: %s", // 升级协调器表schema失败，键列无法迁移
                columnName)); // 列名
      }
    }

    for (String columnName : potentialMissingColumnNames) { // 再次遍历可能缺失的列
      if (currentMetadata.getColumnNames().contains(columnName)) { // 检查列是否已存在
        continue; // 列已存在，跳过
      }
      DataType columnDataType = Coordinator.TABLE_METADATA.getColumnDataType(columnName); // 获取列数据类型
      admin.addNewColumnToTable( // 添加缺失的列
          coordinatorNamespace, Coordinator.TABLE, columnName, columnDataType); // 参数：命名空间、表名、列名、数据类型
    }
  }

  @Override // 实现接口方法
  public void close() { // 关闭管理器，释放资源
    admin.close(); // 委托给底层存储管理器关闭
  }

  private void checkNamespace(String namespace) { // 检查命名空间是否合法（不能是协调器命名空间）
    if (namespace.equals(coordinatorNamespace)) { // 检查是否是协调器命名空间
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.CONSENSUS_COMMIT_COORDINATOR_NAMESPACE_SPECIFIED.buildMessage(namespace)); // 构建不能指定协调器命名空间的错误消息
    }
  }

  private boolean isTransactionMetadataDecouplingEnabled(Map<String, String> options) { // 检查是否启用了事务元数据解耦模式
    return options.containsKey(TRANSACTION_METADATA_DECOUPLING) // 检查选项中是否包含解耦配置键
        && options.get(TRANSACTION_METADATA_DECOUPLING).equalsIgnoreCase("true"); // 检查配置值是否为true
  }

  private void throwIfTransactionMetadataDecouplingUnsupported(String namespace) // 如果存储不支持事务元数据解耦则抛出异常
      throws ExecutionException { // 可能抛出存储执行异常
    StorageInfo storageInfo = admin.getStorageInfo(namespace); // 获取存储信息
    if ((storageInfo.getMutationAtomicityUnit() != StorageInfo.MutationAtomicityUnit.STORAGE // 检查变更原子性单位是否是存储级
        && storageInfo.getMutationAtomicityUnit() != StorageInfo.MutationAtomicityUnit.NAMESPACE)) { // 或命名空间级
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.CONSENSUS_COMMIT_TRANSACTION_METADATA_DECOUPLING_NOT_SUPPORTED_STORAGE // 构建存储不支持事务元数据解耦的错误消息
              .buildMessage(storageInfo.getStorageName())); // 存储名称
    }
    if (!storageInfo.isConsistentVirtualTableReadGuaranteed()) { // 检查是否保证虚拟表的一致性读取
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.CONSENSUS_COMMIT_TRANSACTION_METADATA_CONSISTENT_READS_NOT_GUARANTEED_STORAGE // 构建存储不保证虚拟表一致性读取的错误消息
              .buildMessage(storageInfo.getStorageName())); // 存储名称
    }
  }

  private void throwIfTransactionMetadataDecouplingApplied( // 如果应用了事务元数据解耦则抛出异常（不支持的操作）
      String namespace, String table, String method) throws ExecutionException { // 参数：命名空间、表名、方法名
    if (admin.tableExists(namespace, table) // 检查表是否存在
        && admin.getVirtualTableInfo(namespace, table).isPresent()) { // 检查是否是虚拟表
      throw new UnsupportedOperationException( // 抛出不支持操作异常
          "Currently, " // 错误消息：当前不支持对应用了事务元数据解耦的表执行该操作
              + method // 方法名
              + " is not supported for tables that applies transaction metadata decoupling"); // 错误消息后缀
    }
  }
}