package com.scalar.db.storage.objectstorage;

import com.fasterxml.jackson.core.type.TypeReference;
import com.google.common.base.Splitter;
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
import com.scalar.db.util.ScalarDbUtils;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import javax.annotation.concurrent.ThreadSafe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ThreadSafe
public class ObjectStorageAdmin implements DistributedStorageAdmin { // 管理对象存储的命名空间和表元数据的Admin实现类，支持创建、删除、查询命名空间和表等操作
  public static final String NAMESPACE_METADATA_TABLE = "namespaces"; // 存储命名空间元数据的表名常量
  public static final String TABLE_METADATA_TABLE = "metadata"; // 存储表元数据的表名常量

  private static final Logger logger = LoggerFactory.getLogger(ObjectStorageAdmin.class); // 日志记录器，用于记录操作日志和异常信息
  private static final StorageInfo STORAGE_INFO = // 存储信息常量，描述对象存储的特性：原子性单元为分区级别、无变更数量限制、不支持事务
      new StorageInfoImpl(
          "object_storage", // 存储类型标识为对象存储
          StorageInfo.MutationAtomicityUnit.PARTITION, // 变更的原子性单元为分区级别
          // No limit on the number of mutations // 不限制变更操作的数量
          Integer.MAX_VALUE, // 最大变更数量设为整型最大值，表示无限制
          false); // 不支持事务功能

  private final ObjectStorageWrapper wrapper; // 对象存储包装器，用于实际的底层对象存储操作
  private final String metadataNamespace; // 元数据所在的命名空间，所有元数据表都存储在此命名空间下

  @Inject
  public ObjectStorageAdmin(DatabaseConfig databaseConfig) { // 构造函数，通过依赖注入创建ObjectStorageAdmin实例
    ObjectStorageConfig objectStorageConfig = // 从数据库配置中提取对象存储特定的配置
        ObjectStorageUtils.getObjectStorageConfig(databaseConfig);
    wrapper = ObjectStorageWrapperFactory.create(objectStorageConfig); // 使用工厂模式创建对象存储包装器实例
    metadataNamespace = objectStorageConfig.getMetadataNamespace(); // 从配置中获取元数据存储的命名空间名称
  }

  ObjectStorageAdmin(ObjectStorageWrapper wrapper, ObjectStorageConfig objectStorageConfig) { // 测试用构造函数，直接使用提供的包装器和配置
    this.wrapper = wrapper; // 设置对象存储包装器
    metadataNamespace = objectStorageConfig.getMetadataNamespace(); // 设置元数据命名空间
  }

  private static String getTableMetadataKey(String namespace, String table) { // 根据命名空间和表名生成表元数据的唯一键
    return String.join( // 使用连接符将命名空间和表名拼接成元数据键
        String.valueOf(ObjectStorageUtils.CONCATENATED_KEY_DELIMITER), namespace, table); // 使用预定义的分隔符连接命名空间和表名
  }

  private static String getNamespaceNameFromTableMetadataKey(String tableMetadataKey) { // 从表元数据键中提取命名空间名称
    List<String> parts = // 使用分隔符分割表元数据键
        Splitter.on(ObjectStorageUtils.CONCATENATED_KEY_DELIMITER).splitToList(tableMetadataKey);
    if (parts.size() != 2 || parts.get(0).isEmpty()) { // 验证分割后的部分必须为2个且第一部分非空
      throw new IllegalArgumentException("Invalid table metadata key: " + tableMetadataKey); // 如果格式无效则抛出异常
    }
    return parts.get(0); // 返回第一部分作为命名空间名称
  }

  private static String getTableNameFromTableMetadataKey(String tableMetadataKey) { // 从表元数据键中提取表名称
    List<String> parts = // 使用分隔符分割表元数据键
        Splitter.on(ObjectStorageUtils.CONCATENATED_KEY_DELIMITER).splitToList(tableMetadataKey);
    if (parts.size() != 2 || parts.get(1).isEmpty()) { // 验证分割后的部分必须为2个且第二部分非空
      throw new IllegalArgumentException("Invalid table metadata key: " + tableMetadataKey); // 如果格式无效则抛出异常
    }
    return parts.get(1); // 返回第二部分作为表名称
  }

  @Override
  public StorageInfo getStorageInfo(String namespace) throws ExecutionException { // 获取存储信息，描述存储系统的特性和限制
    return STORAGE_INFO; // 返回预定义的存储信息常量
  }

  @Override
  public void close() { // 关闭Admin实例，释放资源
    try {
      wrapper.close(); // 关闭对象存储包装器
    } catch (ObjectStorageWrapperException e) { // 捕获包装器关闭异常
      logger.warn("Failed to close the ObjectStorageWrapper", e); // 记录警告日志，不中断程序执行
    }
  }

  @Override
  public void createNamespace(String namespace, Map<String, String> options) // 创建新的命名空间，将命名空间元数据插入到元数据表中
      throws ExecutionException {
    try {
      // Insert the namespace metadata // 插入命名空间元数据
      Map<String, String> readVersionMap = new HashMap<>(); // 用于存储读取版本信息的映射表，用于乐观并发控制
      Map<String, ObjectStorageNamespaceMetadata> metadataTable = // 获取当前的命名空间元数据表
          getNamespaceMetadataTable(readVersionMap);
      assert !metadataTable.containsKey(namespace); // 断言命名空间不存在，避免重复创建
      if (metadataTable.isEmpty()) { // 如果元数据表为空，说明是第一次创建命名空间
        Map<String, ObjectStorageNamespaceMetadata> newMetadataTable = // 创建只包含新命名空间的元数据表
            Collections.singletonMap(namespace, new ObjectStorageNamespaceMetadata(namespace));
        insertMetadataTable(NAMESPACE_METADATA_TABLE, newMetadataTable); // 直接插入新的元数据表
      } else { // 如果元数据表不为空，需要更新现有表
        metadataTable.put(namespace, new ObjectStorageNamespaceMetadata(namespace)); // 将新命名空间添加到现有元数据表中
        updateMetadataTable( // 更新元数据表，使用读取版本进行乐观并发控制
            NAMESPACE_METADATA_TABLE, metadataTable, readVersionMap.get(NAMESPACE_METADATA_TABLE));
      }
    } catch (Exception e) { // 捕获所有异常
      throw new ExecutionException( // 包装为执行异常抛出
          String.format("Failed to create the namespace %s", namespace), e);
    }
  }

  @Override
  public void createTable( // 创建新的表，将表元数据插入到元数据表中
      String namespace, String table, TableMetadata metadata, Map<String, String> options)
      throws ExecutionException {
    try {
      checkTableMetadata(metadata); // 检查表元数据是否合法，如不支持二级索引
      // Insert the table metadata // 插入表元数据
      String tableMetadataKey = getTableMetadataKey(namespace, table); // 生成表元数据的唯一键
      Map<String, String> readVersionMap = new HashMap<>(); // 用于存储读取版本信息的映射表
      Map<String, ObjectStorageTableMetadata> metadataTable = // 获取当前的表元数据表
          getTableMetadataTable(readVersionMap);
      assert !metadataTable.containsKey(tableMetadataKey); // 断言表不存在，避免重复创建
      if (metadataTable.isEmpty()) { // 如果元数据表为空，说明是第一次创建表
        Map<String, ObjectStorageTableMetadata> newMetadataTable = // 创建只包含新表的元数据表
            Collections.singletonMap(tableMetadataKey, new ObjectStorageTableMetadata(metadata));
        insertMetadataTable(TABLE_METADATA_TABLE, newMetadataTable); // 直接插入新的元数据表
      } else { // 如果元数据表不为空，需要更新现有表
        metadataTable.put(tableMetadataKey, new ObjectStorageTableMetadata(metadata)); // 将新表添加到现有元数据表中
        updateMetadataTable( // 更新元数据表，使用读取版本进行乐观并发控制
            TABLE_METADATA_TABLE, metadataTable, readVersionMap.get(TABLE_METADATA_TABLE));
      }
    } catch (Exception e) { // 捕获所有异常
      throw new ExecutionException( // 包装为执行异常抛出
          String.format(
              "Failed to create the table %s", ScalarDbUtils.getFullTableName(namespace, table)),
          e);
    }
  }

  @Override
  public void dropTable(String namespace, String table) throws ExecutionException { // 删除表，包括删除表数据和表元数据
    try {
      deleteTableData(namespace, table); // 首先删除表的所有数据
      // Delete the table metadata // 删除表元数据
      String tableMetadataKey = getTableMetadataKey(namespace, table); // 生成表元数据的唯一键
      Map<String, String> readVersionMap = new HashMap<>(); // 用于存储读取版本信息的映射表
      Map<String, ObjectStorageTableMetadata> metadataTable = // 获取当前的表元数据表
          getTableMetadataTable(readVersionMap);
      assert metadataTable.containsKey(tableMetadataKey); // 断言表存在
      metadataTable.remove(tableMetadataKey); // 从元数据表中移除该表
      String readVersion = readVersionMap.get(TABLE_METADATA_TABLE); // 获取读取版本
      if (metadataTable.isEmpty()) { // 如果删除后元数据表为空
        deleteMetadataTable(TABLE_METADATA_TABLE, readVersion); // 直接删除整个元数据表
      } else { // 如果元数据表不为空
        updateMetadataTable(TABLE_METADATA_TABLE, metadataTable, readVersion); // 更新元数据表
      }
    } catch (Exception e) { // 捕获所有异常
      throw new ExecutionException( // 包装为执行异常抛出
          String.format(
              "Failed to drop the table %s", ScalarDbUtils.getFullTableName(namespace, table)),
          e);
    }
  }

  @Override
  public void createIndex( // 创建索引，对象存储不支持此操作
      String namespace, String table, String columnName, Map<String, String> options)
      throws ExecutionException {
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.OBJECT_STORAGE_INDEX_NOT_SUPPORTED.buildMessage());
  }

  @Override
  public void dropIndex(String namespace, String table, String columnName) // 删除索引，对象存储不支持此操作
      throws ExecutionException {
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.OBJECT_STORAGE_INDEX_NOT_SUPPORTED.buildMessage());
  }

  @Override
  public void dropNamespace(String namespace) throws ExecutionException { // 删除命名空间，从元数据表中移除命名空间元数据
    try {
      // Delete the namespace metadata // 删除命名空间元数据
      Map<String, String> readVersionMap = new HashMap<>(); // 用于存储读取版本信息的映射表
      Map<String, ObjectStorageNamespaceMetadata> metadataTable = // 获取当前的命名空间元数据表
          getNamespaceMetadataTable(readVersionMap);
      assert metadataTable.containsKey(namespace); // 断言命名空间存在
      metadataTable.remove(namespace); // 从元数据表中移除该命名空间
      String readVersion = readVersionMap.get(NAMESPACE_METADATA_TABLE); // 获取读取版本
      if (metadataTable.isEmpty()) { // 如果删除后元数据表为空
        deleteMetadataTable(NAMESPACE_METADATA_TABLE, readVersion); // 直接删除整个元数据表
      } else { // 如果元数据表不为空
        updateMetadataTable(NAMESPACE_METADATA_TABLE, metadataTable, readVersion); // 更新元数据表
      }
    } catch (Exception e) { // 捕获所有异常
      throw new ExecutionException( // 包装为执行异常抛出
          String.format("Failed to drop the namespace %s", namespace), e);
    }
  }

  @Override
  public void truncateTable(String namespace, String table) throws ExecutionException { // 清空表数据，保留表结构
    try {
      deleteTableData(namespace, table); // 删除表的所有数据
    } catch (Exception e) { // 捕获所有异常
      throw new ExecutionException( // 包装为执行异常抛出
          String.format(
              "Failed to truncate the table %s", ScalarDbUtils.getFullTableName(namespace, table)),
          e);
    }
  }

  @Nullable
  @Override
  public TableMetadata getTableMetadata(String namespace, String table) throws ExecutionException { // 获取指定表的元数据
    try {
      String tableMetadataKey = getTableMetadataKey(namespace, table); // 生成表元数据的唯一键
      Map<String, ObjectStorageTableMetadata> metadataTable = getTableMetadataTable(); // 获取表元数据表
      ObjectStorageTableMetadata tableMetadata = metadataTable.get(tableMetadataKey); // 从元数据表中获取指定表的元数据
      return tableMetadata != null ? tableMetadata.toTableMetadata() : null; // 如果存在则转换并返回，否则返回null
    } catch (Exception e) { // 捕获所有异常
      throw new ExecutionException( // 包装为执行异常抛出
          String.format(
              "Failed to get the table metadata of %s",
              ScalarDbUtils.getFullTableName(namespace, table)),
          e);
    }
  }

  @Override
  public Set<String> getNamespaceTableNames(String namespace) throws ExecutionException { // 获取指定命名空间下的所有表名
    try {
      if (!namespaceExists(namespace)) { // 检查命名空间是否存在
        return Collections.emptySet(); // 如果不存在则返回空集合
      }
      Map<String, ObjectStorageTableMetadata> metadataTable = getTableMetadataTable(); // 获取表元数据表
      return metadataTable.keySet().stream() // 遍历所有表元数据键
          .filter( // 过滤出属于指定命名空间的表
              tableMetadataKey ->
                  getNamespaceNameFromTableMetadataKey(tableMetadataKey).equals(namespace))
          .map(ObjectStorageAdmin::getTableNameFromTableMetadataKey) // 从键中提取表名
          .collect(Collectors.toSet()); // 收集为Set集合返回
    } catch (Exception e) { // 捕获所有异常
      throw new ExecutionException( // 包装为执行异常抛出
          String.format("Failed to get the tables in the namespace %s", namespace), e);
    }
  }

  @Override
  public boolean namespaceExists(String namespace) throws ExecutionException { // 检查命名空间是否存在
    if (metadataNamespace.equals(namespace)) { // 元数据命名空间总是存在
      return true; // 直接返回true
    }
    try {
      return getNamespaceMetadataTable().containsKey(namespace); // 从命名空间元数据表中查找
    } catch (Exception e) { // 捕获所有异常
      throw new ExecutionException( // 包装为执行异常抛出
          String.format("Failed to check the existence of the namespace %s", namespace), e);
    }
  }

  @Override
  public void repairNamespace(String namespace, Map<String, String> options) // 修复命名空间，确保命名空间元数据存在
      throws ExecutionException {
    try {
      // Upsert the namespace metadata // 更新或插入命名空间元数据
      Map<String, String> readVersionMap = new HashMap<>(); // 用于存储读取版本信息的映射表
      Map<String, ObjectStorageNamespaceMetadata> metadataTable = // 获取当前的命名空间元数据表
          getNamespaceMetadataTable(readVersionMap);
      if (metadataTable.isEmpty()) { // 如果元数据表为空
        insertMetadataTable( // 插入新的元数据表
            NAMESPACE_METADATA_TABLE,
            Collections.singletonMap(namespace, new ObjectStorageNamespaceMetadata(namespace)));
      } else { // 如果元数据表不为空
        metadataTable.put(namespace, new ObjectStorageNamespaceMetadata(namespace)); // 更新或插入命名空间
        updateMetadataTable( // 更新元数据表
            NAMESPACE_METADATA_TABLE, metadataTable, readVersionMap.get(NAMESPACE_METADATA_TABLE));
      }
    } catch (Exception e) { // 捕获所有异常
      throw new ExecutionException( // 包装为执行异常抛出
          String.format("Failed to repair the namespace %s", namespace), e);
    }
  }

  @Override
  public void importTable( // 导入表，对象存储不支持此操作
      String namespace,
      String table,
      Map<String, String> options,
      Map<String, DataType> overrideColumnsType)
      throws ExecutionException {
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.OBJECT_STORAGE_IMPORT_NOT_SUPPORTED.buildMessage());
  }

  @Override
  public void repairTable( // 修复表，确保表元数据存在
      String namespace, String table, TableMetadata metadata, Map<String, String> options)
      throws ExecutionException {
    try {
      checkTableMetadata(metadata); // 检查表元数据是否合法
      // Upsert the table metadata // 更新或插入表元数据
      String tableMetadataKey = getTableMetadataKey(namespace, table); // 生成表元数据的唯一键
      Map<String, String> readVersionMap = new HashMap<>(); // 用于存储读取版本信息的映射表
      Map<String, ObjectStorageTableMetadata> metadataTable = // 获取当前的表元数据表
          getTableMetadataTable(readVersionMap);
      if (metadataTable.isEmpty()) { // 如果元数据表为空
        insertMetadataTable( // 插入新的元数据表
            TABLE_METADATA_TABLE,
            Collections.singletonMap(tableMetadataKey, new ObjectStorageTableMetadata(metadata)));
      } else { // 如果元数据表不为空
        metadataTable.put(tableMetadataKey, new ObjectStorageTableMetadata(metadata)); // 更新或插入表元数据
        updateMetadataTable( // 更新元数据表
            TABLE_METADATA_TABLE, metadataTable, readVersionMap.get(TABLE_METADATA_TABLE));
      }
    } catch (Exception e) { // 捕获所有异常
      throw new ExecutionException( // 包装为执行异常抛出
          String.format(
              "Failed to repair the table %s", ScalarDbUtils.getFullTableName(namespace, table)),
          e);
    }
  }

  @Override
  public void addNewColumnToTable( // 向表中添加新列
      String namespace, String table, String columnName, DataType columnType)
      throws ExecutionException {
    try {
      // Update the table metadata // 更新表元数据
      String tableMetadataKey = getTableMetadataKey(namespace, table); // 生成表元数据的唯一键
      Map<String, String> readVersionMap = new HashMap<>(); // 用于存储读取版本信息的映射表
      Map<String, ObjectStorageTableMetadata> metadataTable = // 获取当前的表元数据表
          getTableMetadataTable(readVersionMap);
      TableMetadata currentTableMetadata = metadataTable.get(tableMetadataKey).toTableMetadata(); // 获取当前表元数据
      TableMetadata updatedTableMetadata = // 构建新的表元数据，添加新列
          TableMetadata.newBuilder(currentTableMetadata).addColumn(columnName, columnType).build();
      metadataTable.put(tableMetadataKey, new ObjectStorageTableMetadata(updatedTableMetadata)); // 更新元数据表
      updateMetadataTable( // 更新元数据表到存储
          TABLE_METADATA_TABLE, metadataTable, readVersionMap.get(TABLE_METADATA_TABLE));
    } catch (Exception e) { // 捕获所有异常
      throw new ExecutionException( // 包装为执行异常抛出
          String.format(
              "Failed to add a new column to the table %s",
              ScalarDbUtils.getFullTableName(namespace, table)),
          e);
    }
  }

  @Override
  public void dropColumnFromTable(String namespace, String table, String columnName) // 从表中删除列，对象存储不支持此操作
      throws ExecutionException {
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.OBJECT_STORAGE_DROP_COLUMN_NOT_SUPPORTED.buildMessage());
  }

  @Override
  public void renameColumn( // 重命名列，对象存储不支持此操作
      String namespace, String table, String oldColumnName, String newColumnName)
      throws ExecutionException {
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.OBJECT_STORAGE_RENAME_COLUMN_NOT_SUPPORTED.buildMessage());
  }

  @Override
  public void alterColumnType( // 修改列类型，对象存储不支持此操作
      String namespace, String table, String columnName, DataType newColumnType)
      throws ExecutionException {
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.OBJECT_STORAGE_ALTER_COLUMN_TYPE_NOT_SUPPORTED.buildMessage());
  }

  @Override
  public void renameTable(String namespace, String oldTableName, String newTableName) // 重命名表，对象存储不支持此操作
      throws ExecutionException {
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.OBJECT_STORAGE_RENAME_TABLE_NOT_SUPPORTED.buildMessage());
  }

  @Override
  public Set<String> getNamespaceNames() throws ExecutionException { // 获取所有命名空间名称
    try {
      return getNamespaceMetadataTable().keySet(); // 返回命名空间元数据表的键集合
    } catch (Exception e) { // 捕获所有异常
      throw new ExecutionException("Failed to get the namespace names", e); // 包装为执行异常抛出
    }
  }

  @Override
  public void upgrade(Map<String, String> options) throws ExecutionException { // 升级存储系统
    // Currently, nothing needs to be upgraded. Do nothing. // 当前不需要升级，不做任何操作
  }

  @Override
  public void createVirtualTable( // 创建虚拟表，对象存储不支持此操作
      String namespace,
      String table,
      String leftSourceNamespace,
      String leftSourceTable,
      String rightSourceNamespace,
      String rightSourceTable,
      VirtualTableJoinType joinType,
      Map<String, String> options) {
    throw new AssertionError("CommonDistributedStorageAdmin should not call this method"); // 断言错误，此方法不应被调用
  }

  @Override
  public Optional<VirtualTableInfo> getVirtualTableInfo(String namespace, String table) { // 获取虚拟表信息
    // Virtual tables are not supported. // 虚拟表不受支持
    return Optional.empty(); // 返回空的Optional
  }

  private Map<String, ObjectStorageNamespaceMetadata> getNamespaceMetadataTable() // 获取命名空间元数据表，不返回版本信息
      throws ExecutionException {
    return getNamespaceMetadataTable(null); // 调用重载方法，传入null表示不需要版本信息
  }

  private Map<String, ObjectStorageNamespaceMetadata> getNamespaceMetadataTable( // 获取命名空间元数据表，可选择返回版本信息
      @Nullable Map<String, String> readVersionMap) throws ExecutionException {
    try {
      Optional<ObjectStorageWrapperResponse> response = // 从对象存储中获取命名空间元数据表
          wrapper.get(ObjectStorageUtils.getObjectKey(metadataNamespace, NAMESPACE_METADATA_TABLE));
      if (!response.isPresent()) { // 如果响应不存在
        return Collections.emptyMap(); // 返回空映射
      }
      if (readVersionMap != null) { // 如果需要版本信息
        readVersionMap.put(NAMESPACE_METADATA_TABLE, response.get().getVersion()); // 将版本信息存入映射表
      }
      return Serializer.deserialize( // 反序列化响应负载为命名空间元数据映射
          response.get().getPayload(),
          new TypeReference<Map<String, ObjectStorageNamespaceMetadata>>() {});
    } catch (ObjectStorageWrapperException e) { // 捕获包装器异常
      throw new ExecutionException("Failed to get the metadata table.", e); // 包装为执行异常抛出
    }
  }

  private Map<String, ObjectStorageTableMetadata> getTableMetadataTable() // 获取表元数据表，不返回版本信息
      throws ExecutionException {
    return getTableMetadataTable(null); // 调用重载方法，传入null表示不需要版本信息
  }

  private Map<String, ObjectStorageTableMetadata> getTableMetadataTable( // 获取表元数据表，可选择返回版本信息
      @Nullable Map<String, String> readVersionMap) throws ExecutionException {
    try {
      Optional<ObjectStorageWrapperResponse> response = // 从对象存储中获取表元数据表
          wrapper.get(ObjectStorageUtils.getObjectKey(metadataNamespace, TABLE_METADATA_TABLE));
      if (!response.isPresent()) { // 如果响应不存在
        return Collections.emptyMap(); // 返回空映射
      }
      if (readVersionMap != null) { // 如果需要版本信息
        readVersionMap.put(TABLE_METADATA_TABLE, response.get().getVersion()); // 将版本信息存入映射表
      }
      return Serializer.deserialize( // 反序列化响应负载为表元数据映射
          response.get().getPayload(),
          new TypeReference<Map<String, ObjectStorageTableMetadata>>() {});
    } catch (ObjectStorageWrapperException e) { // 捕获包装器异常
      throw new ExecutionException("Failed to get the metadata table.", e); // 包装为执行异常抛出
    }
  }

  private <T> void insertMetadataTable(String table, Map<String, T> metadataTable) // 插入元数据表到对象存储
      throws ExecutionException {
    try {
      wrapper.insert( // 调用包装器插入操作
          ObjectStorageUtils.getObjectKey(metadataNamespace, table), // 生成对象键
          Serializer.serialize(metadataTable)); // 序列化元数据表
    } catch (ObjectStorageWrapperException e) { // 捕获包装器异常
      throw new ExecutionException("Failed to insert the metadata table.", e); // 包装为执行异常抛出
    }
  }

  private <T> void updateMetadataTable( // 更新元数据表到对象存储
      String table, Map<String, T> metadataTable, String readVersion) throws ExecutionException {
    try {
      wrapper.update( // 调用包装器更新操作
          ObjectStorageUtils.getObjectKey(metadataNamespace, table), // 生成对象键
          Serializer.serialize(metadataTable), // 序列化元数据表
          readVersion); // 使用读取版本进行乐观并发控制
    } catch (Exception e) { // 捕获所有异常
      throw new ExecutionException("Failed to update the metadata table.", e); // 包装为执行异常抛出
    }
  }

  private void deleteMetadataTable(String table, String readVersion) throws ExecutionException { // 从对象存储中删除元数据表
    try {
      wrapper.delete(ObjectStorageUtils.getObjectKey(metadataNamespace, table), readVersion); // 调用包装器删除操作，使用读取版本
    } catch (Exception e) { // 捕获所有异常
      throw new ExecutionException("Failed to delete the metadata table.", e); // 包装为执行异常抛出
    }
  }

  private void deleteTableData(String namespace, String table) throws ExecutionException { // 删除表的所有数据
    try {
      wrapper.deleteByPrefix(ObjectStorageUtils.getObjectKey(namespace, table, "")); // 按前缀删除所有表数据对象
    } catch (Exception e) { // 捕获所有异常
      throw new ExecutionException( // 包装为执行异常抛出
          String.format(
              "Failed to delete the table data of %s",
              ScalarDbUtils.getFullTableName(namespace, table)),
          e);
    }
  }

  private void checkTableMetadata(TableMetadata metadata) { // 检查表元数据是否符合对象存储的要求
    Set<String> secondaryIndexNames = metadata.getSecondaryIndexNames(); // 获取二级索引名称集合
    if (!secondaryIndexNames.isEmpty()) { // 如果存在二级索引
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.OBJECT_STORAGE_INDEX_NOT_SUPPORTED.buildMessage());
    }
  }
}
