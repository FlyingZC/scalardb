package com.scalar.db.common;

import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.StorageInfo;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.api.VirtualTableInfo;
import com.scalar.db.api.VirtualTableJoinType;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import com.scalar.db.util.ScalarDbUtils;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;

public class CommonDistributedStorageAdmin implements DistributedStorageAdmin { // 分布式存储管理器的通用实现类，提供跨存储后端的一致性验证和错误处理，作为装饰器模式包装实际的存储管理器实现

  private final DistributedStorageAdmin admin; // 底层实际的分布式存储管理器实现，所有操作最终委托给此对象执行
  private final String systemNamespaceName; // 系统命名空间名称，用于保护系统表不被用户操作影响，通常存储事务元数据

  @SuppressFBWarnings("EI_EXPOSE_REP2")
  public CommonDistributedStorageAdmin(DistributedStorageAdmin admin, DatabaseConfig config) { // 构造函数，接收实际的存储管理器和数据库配置，初始化通用管理器
    this.admin = admin; // 保存传入的底层存储管理器引用
    systemNamespaceName = config.getSystemNamespaceName(); // 从配置中获取系统命名空间名称
  }

  @Override
  public void createNamespace(String namespace, Map<String, String> options) // 创建命名空间，执行前置验证并调用底层存储管理器创建
      throws ExecutionException {
    if (systemNamespaceName.equals(namespace)) { // 检查是否尝试创建系统命名空间
      throw new IllegalArgumentException( // 抛出非法参数异常，禁止创建系统命名空间
          CoreError.SYSTEM_NAMESPACE_SPECIFIED.buildMessage(namespace));
    }
    if (namespaceExists(namespace)) { // 检查命名空间是否已存在
      throw new IllegalArgumentException( // 抛出非法参数异常，命名空间已存在
          CoreError.NAMESPACE_ALREADY_EXISTS.buildMessage(namespace));
    }

    try {
      admin.createNamespace(namespace, options); // 调用底层存储管理器创建命名空间
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException(CoreError.CREATING_NAMESPACE_FAILED.buildMessage(namespace), e); // 重新抛出包装后的异常，提供更清晰的错误信息
    }
  }

  @Override
  public void createTable( // 创建表，执行前置验证包括命名空间存在性、表名唯一性和加密列检查
      String namespace, String table, TableMetadata metadata, Map<String, String> options)
      throws ExecutionException {
    if (!namespaceExists(namespace)) { // 检查命名空间是否存在
      throw new IllegalArgumentException(CoreError.NAMESPACE_NOT_FOUND.buildMessage(namespace)); // 抛出异常，命名空间不存在
    }
    if (tableExists(namespace, table)) { // 检查表是否已存在
      throw new IllegalArgumentException( // 抛出异常，表已存在
          CoreError.TABLE_ALREADY_EXISTS.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table)));
    }

    if (!metadata.getEncryptedColumnNames().isEmpty()) { // 检查是否包含加密列
      throw new UnsupportedOperationException(CoreError.ENCRYPTION_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，当前版本不支持加密列
    }

    try {
      admin.createTable(namespace, table, metadata, options); // 调用底层存储管理器创建表
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.CREATING_TABLE_FAILED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table)),
          e);
    }
  }

  @Override
  public void dropTable(String namespace, String table) throws ExecutionException { // 删除表，验证表存在性后执行删除操作
    if (!tableExists(namespace, table)) { // 检查表是否存在
      throw new IllegalArgumentException( // 抛出异常，表不存在
          CoreError.TABLE_NOT_FOUND.buildMessage(ScalarDbUtils.getFullTableName(namespace, table)));
    }

    try {
      admin.dropTable(namespace, table); // 调用底层存储管理器删除表
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.DROPPING_TABLE_FAILED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table)),
          e);
    }
  }

  @Override
  public void dropNamespace(String namespace) throws ExecutionException { // 删除命名空间，执行多项验证包括系统命名空间保护、存在性检查和空命名空间检查
    if (systemNamespaceName.equals(namespace)) { // 检查是否尝试删除系统命名空间
      throw new IllegalArgumentException( // 抛出异常，禁止删除系统命名空间
          CoreError.SYSTEM_NAMESPACE_SPECIFIED.buildMessage(namespace));
    }
    if (!namespaceExists(namespace)) { // 检查命名空间是否存在
      throw new IllegalArgumentException(CoreError.NAMESPACE_NOT_FOUND.buildMessage(namespace)); // 抛出异常，命名空间不存在
    }
    if (!getNamespaceTableNames(namespace).isEmpty()) { // 检查命名空间是否为空
      throw new IllegalArgumentException( // 抛出异常，命名空间非空
          CoreError.NAMESPACE_NOT_EMPTY.buildMessage(namespace, getNamespaceTableNames(namespace)));
    }

    try {
      admin.dropNamespace(namespace); // 调用底层存储管理器删除命名空间
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException(CoreError.DROPPING_NAMESPACE_FAILED.buildMessage(namespace), e); // 重新抛出包装后的异常
    }
  }

  @Override
  public void truncateTable(String namespace, String table) throws ExecutionException { // 清空表数据，删除所有行但保留表结构
    if (!tableExists(namespace, table)) { // 检查表是否存在
      throw new IllegalArgumentException( // 抛出异常，表不存在
          CoreError.TABLE_NOT_FOUND.buildMessage(ScalarDbUtils.getFullTableName(namespace, table)));
    }

    try {
      admin.truncateTable(namespace, table); // 调用底层存储管理器清空表
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.TRUNCATING_TABLE_FAILED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table)),
          e);
    }
  }

  @Override
  public void createIndex( // 创建索引，验证表存在性、列存在性和索引唯一性后执行创建
      String namespace, String table, String columnName, Map<String, String> options)
      throws ExecutionException {
    TableMetadata tableMetadata = getTableMetadata(namespace, table); // 获取表元数据
    if (tableMetadata == null) { // 检查表是否存在
      throw new IllegalArgumentException( // 抛出异常，表不存在
          CoreError.TABLE_NOT_FOUND.buildMessage(ScalarDbUtils.getFullTableName(namespace, table)));
    }
    if (!tableMetadata.getColumnNames().contains(columnName)) { // 检查列是否存在
      throw new IllegalArgumentException( // 抛出异常，列不存在
          CoreError.COLUMN_NOT_FOUND2.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table), columnName));
    }

    if (indexExists(namespace, table, columnName)) { // 检查索引是否已存在
      throw new IllegalArgumentException( // 抛出异常，索引已存在
          CoreError.INDEX_ALREADY_EXISTS.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table), columnName));
    }

    try {
      admin.createIndex(namespace, table, columnName, options); // 调用底层存储管理器创建索引
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.CREATING_INDEX_FAILED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table), columnName),
          e);
    }
  }

  @Override
  public void dropIndex(String namespace, String table, String columnName) // 删除索引，验证表和索引存在性后执行删除
      throws ExecutionException {
    if (!tableExists(namespace, table)) { // 检查表是否存在
      throw new IllegalArgumentException( // 抛出异常，表不存在
          CoreError.TABLE_NOT_FOUND.buildMessage(ScalarDbUtils.getFullTableName(namespace, table)));
    }

    if (!indexExists(namespace, table, columnName)) { // 检查索引是否存在
      throw new IllegalArgumentException( // 抛出异常，索引不存在
          CoreError.INDEX_NOT_FOUND.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table), columnName));
    }

    try {
      admin.dropIndex(namespace, table, columnName); // 调用底层存储管理器删除索引
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.DROPPING_INDEX_FAILED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table), columnName),
          e);
    }
  }

  @Nullable
  @Override
  public TableMetadata getTableMetadata(String namespace, String table) throws ExecutionException { // 获取表元数据，包含表结构信息如列定义、主键、索引等
    try {
      return admin.getTableMetadata(namespace, table); // 调用底层存储管理器获取表元数据
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.GETTING_TABLE_METADATA_FAILED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table)),
          e);
    }
  }

  @Override
  public Set<String> getNamespaceTableNames(String namespace) throws ExecutionException { // 获取指定命名空间下的所有表名集合
    try {
      return admin.getNamespaceTableNames(namespace); // 调用底层存储管理器获取表名集合
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.GETTING_TABLE_NAMES_IN_NAMESPACE_FAILED.buildMessage(namespace), e);
    }
  }

  @Override
  public boolean namespaceExists(String namespace) throws ExecutionException { // 检查命名空间是否存在，系统命名空间总是返回true
    if (systemNamespaceName.equals(namespace)) { // 检查是否为系统命名空间
      return true; // 系统命名空间总是存在
    }
    try {
      return admin.namespaceExists(namespace); // 调用底层存储管理器检查命名空间存在性
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.CHECKING_NAMESPACE_EXISTENCE_FAILED.buildMessage(namespace), e);
    }
  }

  @Override
  public boolean tableExists(String namespace, String table) throws ExecutionException { // 检查表是否存在，使用父接口的默认实现
    try {
      return DistributedStorageAdmin.super.tableExists(namespace, table); // 调用父接口的默认实现检查表存在性
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.CHECKING_TABLE_EXISTENCE_FAILED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table)),
          e);
    }
  }

  @Override
  public boolean indexExists(String namespace, String table, String columnName) // 检查索引是否存在，使用父接口的默认实现
      throws ExecutionException {
    try {
      return DistributedStorageAdmin.super.indexExists(namespace, table, columnName); // 调用父接口的默认实现检查索引存在性
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.CHECKING_INDEX_EXISTENCE_FAILED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table), columnName),
          e);
    }
  }

  @Override
  public void repairNamespace(String namespace, Map<String, String> options) // 修复命名空间，用于修复损坏的元数据或结构
      throws ExecutionException {
    try {
      admin.repairNamespace(namespace, options); // 调用底层存储管理器修复命名空间
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException(CoreError.REPAIRING_NAMESPACE_FAILED.buildMessage(namespace), e); // 重新抛出包装后的异常
    }
  }

  @Override
  public void repairTable( // 修复表，用于修复损坏的表元数据或结构，检查加密列支持
      String namespace, String table, TableMetadata metadata, Map<String, String> options)
      throws ExecutionException {
    if (!metadata.getEncryptedColumnNames().isEmpty()) { // 检查是否包含加密列
      throw new UnsupportedOperationException(CoreError.ENCRYPTION_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常
    }

    try {
      admin.repairTable(namespace, table, metadata, options); // 调用底层存储管理器修复表
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.REPAIRING_TABLE_FAILED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table)),
          e);
    }
  }

  @Override
  public void addNewColumnToTable( // 向表添加新列，验证表存在性和列名唯一性后执行添加
      String namespace, String table, String columnName, DataType columnType)
      throws ExecutionException {
    TableMetadata tableMetadata = getTableMetadata(namespace, table); // 获取表元数据
    if (tableMetadata == null) { // 检查表是否存在
      throw new IllegalArgumentException( // 抛出异常，表不存在
          CoreError.TABLE_NOT_FOUND.buildMessage(ScalarDbUtils.getFullTableName(namespace, table)));
    }

    if (tableMetadata.getColumnNames().contains(columnName)) { // 检查列是否已存在
      throw new IllegalArgumentException( // 抛出异常，列已存在
          CoreError.COLUMN_ALREADY_EXISTS.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table), columnName));
    }

    try {
      admin.addNewColumnToTable(namespace, table, columnName, columnType); // 调用底层存储管理器添加新列
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.ADDING_NEW_COLUMN_TO_TABLE_FAILED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table), columnName, columnType),
          e);
    }
  }

  @Override
  public void dropColumnFromTable(String namespace, String table, String columnName) // 从表中删除列，验证列存在性、非主键约束，并自动删除相关索引
      throws ExecutionException {
    TableMetadata tableMetadata = getTableMetadata(namespace, table); // 获取表元数据
    if (tableMetadata == null) { // 检查表是否存在
      throw new IllegalArgumentException( // 抛出异常，表不存在
          CoreError.TABLE_NOT_FOUND.buildMessage(ScalarDbUtils.getFullTableName(namespace, table)));
    }

    if (!tableMetadata.getColumnNames().contains(columnName)) { // 检查列是否存在
      throw new IllegalArgumentException( // 抛出异常，列不存在
          CoreError.COLUMN_NOT_FOUND2.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table), columnName));
    }

    if (tableMetadata.getPartitionKeyNames().contains(columnName) // 检查列是否为分区键
        || tableMetadata.getClusteringKeyNames().contains(columnName)) { // 检查列是否为聚簇键
      throw new IllegalArgumentException( // 抛出异常，不支持删除主键列
          CoreError.DROP_PRIMARY_KEY_COLUMN_NOT_SUPPORTED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table), columnName));
    }

    if (tableMetadata.getSecondaryIndexNames().contains(columnName)) { // 检查列是否有二级索引
      dropIndex(namespace, table, columnName); // 先删除列上的二级索引
    }

    try {
      admin.dropColumnFromTable(namespace, table, columnName); // 调用底层存储管理器删除列
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.DROPPING_COLUMN_FROM_TABLE_FAILED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table), columnName),
          e);
    }
  }

  @Override
  public void renameColumn( // 重命名列，验证表存在性、旧列存在性和新列唯一性后执行重命名
      String namespace, String table, String oldColumnName, String newColumnName)
      throws ExecutionException {
    TableMetadata tableMetadata = getTableMetadata(namespace, table); // 获取表元数据
    if (tableMetadata == null) { // 检查表是否存在
      throw new IllegalArgumentException( // 抛出异常，表不存在
          CoreError.TABLE_NOT_FOUND.buildMessage(ScalarDbUtils.getFullTableName(namespace, table)));
    }

    if (!tableMetadata.getColumnNames().contains(oldColumnName)) { // 检查旧列名是否存在
      throw new IllegalArgumentException( // 抛出异常，旧列不存在
          CoreError.COLUMN_NOT_FOUND2.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table), oldColumnName));
    }

    if (tableMetadata.getColumnNames().contains(newColumnName)) { // 检查新列名是否已存在
      throw new IllegalArgumentException( // 抛出异常，新列名已存在
          CoreError.COLUMN_ALREADY_EXISTS.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table), newColumnName));
    }

    try {
      admin.renameColumn(namespace, table, oldColumnName, newColumnName); // 调用底层存储管理器重命名列
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.RENAMING_COLUMN_FAILED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table), oldColumnName, newColumnName),
          e);
    }
  }

  @Override
  public void alterColumnType( // 修改列的数据类型，验证类型转换的有效性，不允许修改主键或索引列的类型
      String namespace, String table, String columnName, DataType newColumnType)
      throws ExecutionException {
    TableMetadata tableMetadata = getTableMetadata(namespace, table); // 获取表元数据
    if (tableMetadata == null) { // 检查表是否存在
      throw new IllegalArgumentException( // 抛出异常，表不存在
          CoreError.TABLE_NOT_FOUND.buildMessage(ScalarDbUtils.getFullTableName(namespace, table)));
    }

    if (!tableMetadata.getColumnNames().contains(columnName)) { // 检查列是否存在
      throw new IllegalArgumentException( // 抛出异常，列不存在
          CoreError.COLUMN_NOT_FOUND2.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table), columnName));
    }

    if (tableMetadata.getPartitionKeyNames().contains(columnName) // 检查列是否为分区键
        || tableMetadata.getClusteringKeyNames().contains(columnName) // 检查列是否为聚簇键
        || tableMetadata.getSecondaryIndexNames().contains(columnName)) { // 检查列是否有二级索引
      throw new IllegalArgumentException( // 抛出异常，不支持修改主键或索引列的类型
          CoreError.ALTER_PRIMARY_OR_INDEX_KEY_COLUMN_TYPE_NOT_SUPPORTED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table), columnName));
    }

    DataType currentColumnType = tableMetadata.getColumnDataType(columnName); // 获取当前列的数据类型
    if (currentColumnType == newColumnType) { // 检查新类型是否与当前类型相同
      return; // 类型相同无需修改，直接返回
    }
    if (!isTypeConversionValid(currentColumnType, newColumnType)) { // 检查类型转换是否有效
      throw new IllegalArgumentException( // 抛出异常，类型转换无效
          CoreError.INVALID_COLUMN_TYPE_CONVERSION.buildMessage(
              currentColumnType, newColumnType, columnName));
    }

    try {
      admin.alterColumnType(namespace, table, columnName, newColumnType); // 调用底层存储管理器修改列类型
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.ALTERING_COLUMN_TYPE_FAILED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table), columnName, newColumnType),
          e);
    }
  }

  @Override
  public void renameTable(String namespace, String oldTableName, String newTableName) // 重命名表，验证旧表存在性和新表名唯一性后执行重命名
      throws ExecutionException {
    TableMetadata tableMetadata = getTableMetadata(namespace, oldTableName); // 获取旧表元数据
    if (tableMetadata == null) { // 检查旧表是否存在
      throw new IllegalArgumentException( // 抛出异常，表不存在
          CoreError.TABLE_NOT_FOUND.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, oldTableName)));
    }

    if (tableExists(namespace, newTableName)) { // 检查新表名是否已存在
      throw new IllegalArgumentException( // 抛出异常，新表名已存在
          CoreError.TABLE_ALREADY_EXISTS.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, newTableName)));
    }

    try {
      admin.renameTable(namespace, oldTableName, newTableName); // 调用底层存储管理器重命名表
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.RENAMING_TABLE_FAILED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, oldTableName),
              ScalarDbUtils.getFullTableName(namespace, newTableName)),
          e);
    }
  }

  @Override
  public Set<String> getNamespaceNames() throws ExecutionException { // 获取所有命名空间名称，确保系统命名空间始终包含在结果中
    try {
      Set<String> namespaceNames = admin.getNamespaceNames(); // 调用底层存储管理器获取命名空间集合
      if (namespaceNames.contains(systemNamespaceName)) { // 检查系统命名空间是否已存在
        return namespaceNames; // 已存在则直接返回
      }

      // If the system namespace does not exist, add it to the set
      namespaceNames = new HashSet<>(namespaceNames); // 创建新的集合副本
      namespaceNames.add(systemNamespaceName); // 添加系统命名空间
      return namespaceNames; // 返回包含系统命名空间的集合
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException(CoreError.GETTING_NAMESPACE_NAMES_FAILED.buildMessage(), e); // 重新抛出包装后的异常
    }
  }

  @Override
  public void importTable( // 导入表，从现有数据源导入表结构，验证表名唯一性后执行导入
      String namespace,
      String table,
      Map<String, String> options,
      Map<String, DataType> overrideColumnsType)
      throws ExecutionException {
    TableMetadata tableMetadata = getTableMetadata(namespace, table); // 获取表元数据
    if (tableMetadata != null) { // 检查表是否已存在
      throw new IllegalArgumentException( // 抛出异常，表已存在
          CoreError.TABLE_ALREADY_EXISTS.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table)));
    }

    try {
      admin.importTable(namespace, table, options, overrideColumnsType); // 调用底层存储管理器导入表
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.IMPORTING_TABLE_FAILED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table)),
          e);
    }
  }

  @Override
  public void upgrade(Map<String, String> options) throws ExecutionException { // 升级ScalarDB环境，用于版本升级和元数据迁移
    try {
      admin.upgrade(options); // 调用底层存储管理器执行升级
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException(CoreError.UPGRADING_SCALAR_DB_ENV_FAILED.buildMessage(), e); // 重新抛出包装后的异常
    }
  }

  @Override
  public StorageInfo getStorageInfo(String namespace) throws ExecutionException { // 获取存储信息，包含存储类型、原子性单元等元数据
    try {
      return admin.getStorageInfo(namespace); // 调用底层存储管理器获取存储信息
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.GETTING_STORAGE_INFO_FAILED.buildMessage(namespace), e);
    }
  }

  @Override
  public void createVirtualTable( // 创建虚拟表，通过连接两个源表实现数据聚合，执行多项验证确保兼容性
      String namespace,
      String table,
      String leftSourceNamespace,
      String leftSourceTable,
      String rightSourceNamespace,
      String rightSourceTable,
      VirtualTableJoinType joinType,
      Map<String, String> options)
      throws ExecutionException {
    StorageInfo storageInfo = getStorageInfo(leftSourceNamespace); // 获取左侧源表的存储信息
    switch (storageInfo.getMutationAtomicityUnit()) { // 根据原子性单元类型进行验证
      case STORAGE: // 存储级别原子性，所有操作在同一存储中
        break; // 允许跨命名空间创建虚拟表
      case NAMESPACE: // 命名空间级别原子性
        if (!leftSourceNamespace.equals(rightSourceNamespace)) { // 检查两个源表是否在同一命名空间
          throw new IllegalArgumentException( // 抛出异常，源表超出原子性单元范围
              CoreError.VIRTUAL_TABLE_SOURCE_TABLES_OUTSIDE_OF_ATOMICITY_UNIT.buildMessage(
                  storageInfo.getStorageName(),
                  storageInfo.getMutationAtomicityUnit(),
                  ScalarDbUtils.getFullTableName(leftSourceNamespace, leftSourceTable),
                  ScalarDbUtils.getFullTableName(rightSourceNamespace, rightSourceTable)));
        }
        break;
      default: // 其他不支持的原子性单元类型
        throw new UnsupportedOperationException( // 抛出不支持操作异常
            CoreError.VIRTUAL_TABLE_NOT_SUPPORTED_IN_STORAGE.buildMessage(
                storageInfo.getStorageName(), storageInfo.getMutationAtomicityUnit()));
    }

    if (!namespaceExists(namespace)) { // 检查目标命名空间是否存在
      throw new IllegalArgumentException(CoreError.NAMESPACE_NOT_FOUND.buildMessage(namespace)); // 抛出异常，命名空间不存在
    }

    if (tableExists(namespace, table)) { // 检查虚拟表名是否已存在
      throw new IllegalArgumentException( // 抛出异常，表已存在
          CoreError.TABLE_ALREADY_EXISTS.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table)));
    }

    TableMetadata leftSourceTableMetadata = getTableMetadata(leftSourceNamespace, leftSourceTable); // 获取左侧源表元数据
    if (leftSourceTableMetadata == null) { // 检查左侧源表是否存在
      throw new IllegalArgumentException( // 抛出异常，表不存在
          CoreError.TABLE_NOT_FOUND.buildMessage(
              ScalarDbUtils.getFullTableName(leftSourceNamespace, leftSourceTable)));
    }

    TableMetadata rightSourceTableMetadata = // 获取右侧源表元数据
        getTableMetadata(rightSourceNamespace, rightSourceTable);
    if (rightSourceTableMetadata == null) { // 检查右侧源表是否存在
      throw new IllegalArgumentException( // 抛出异常，表不存在
          CoreError.TABLE_NOT_FOUND.buildMessage(
              ScalarDbUtils.getFullTableName(rightSourceNamespace, rightSourceTable)));
    }

    // Check that the partition key and the clustering key names match
    if (!leftSourceTableMetadata // 检查两个源表的分区键名称是否一致
        .getPartitionKeyNames()
        .equals(rightSourceTableMetadata.getPartitionKeyNames())) {
      throw new IllegalArgumentException( // 抛出异常，分区键不匹配
          CoreError.VIRTUAL_TABLE_SOURCE_TABLES_HAVE_DIFFERENT_PRIMARY_KEY.buildMessage(
              ScalarDbUtils.getFullTableName(leftSourceNamespace, leftSourceTable),
              ScalarDbUtils.getFullTableName(rightSourceNamespace, rightSourceTable)));
    }
    if (!leftSourceTableMetadata // 检查两个源表的聚簇键名称是否一致
        .getClusteringKeyNames()
        .equals(rightSourceTableMetadata.getClusteringKeyNames())) {
      throw new IllegalArgumentException( // 抛出异常，聚簇键不匹配
          CoreError.VIRTUAL_TABLE_SOURCE_TABLES_HAVE_DIFFERENT_PRIMARY_KEY.buildMessage(
              ScalarDbUtils.getFullTableName(leftSourceNamespace, leftSourceTable),
              ScalarDbUtils.getFullTableName(rightSourceNamespace, rightSourceTable)));
    }

    // Check that partition key data types match
    for (String partitionKey : leftSourceTableMetadata.getPartitionKeyNames()) { // 遍历所有分区键
      if (leftSourceTableMetadata.getColumnDataType(partitionKey) // 检查分区键数据类型是否一致
          != rightSourceTableMetadata.getColumnDataType(partitionKey)) {
        throw new IllegalArgumentException( // 抛出异常，分区键数据类型不匹配
            CoreError.VIRTUAL_TABLE_SOURCE_TABLES_HAVE_DIFFERENT_PRIMARY_KEY_TYPES.buildMessage(
                partitionKey,
                ScalarDbUtils.getFullTableName(leftSourceNamespace, leftSourceTable),
                ScalarDbUtils.getFullTableName(rightSourceNamespace, rightSourceTable)));
      }
    }

    // Check that clustering key data types and clustering orders match
    for (String clusteringKey : leftSourceTableMetadata.getClusteringKeyNames()) { // 遍历所有聚簇键
      if (leftSourceTableMetadata.getColumnDataType(clusteringKey) // 检查聚簇键数据类型是否一致
          != rightSourceTableMetadata.getColumnDataType(clusteringKey)) {
        throw new IllegalArgumentException( // 抛出异常，聚簇键数据类型不匹配
            CoreError.VIRTUAL_TABLE_SOURCE_TABLES_HAVE_DIFFERENT_PRIMARY_KEY_TYPES.buildMessage(
                clusteringKey,
                ScalarDbUtils.getFullTableName(leftSourceNamespace, leftSourceTable),
                ScalarDbUtils.getFullTableName(rightSourceNamespace, rightSourceTable)));
      }
      if (leftSourceTableMetadata.getClusteringOrder(clusteringKey) // 检查聚簇键排序顺序是否一致
          != rightSourceTableMetadata.getClusteringOrder(clusteringKey)) {
        throw new IllegalArgumentException( // 抛出异常，聚簇键排序顺序不匹配
            CoreError.VIRTUAL_TABLE_SOURCE_TABLES_HAVE_DIFFERENT_CLUSTERING_ORDERS.buildMessage(
                clusteringKey,
                ScalarDbUtils.getFullTableName(leftSourceNamespace, leftSourceTable),
                ScalarDbUtils.getFullTableName(rightSourceNamespace, rightSourceTable)));
      }
    }

    // Check for non-key column name conflicts between sources
    Set<String> primaryKeyColumns = new HashSet<>(leftSourceTableMetadata.getPartitionKeyNames()); // 收集所有主键列名
    primaryKeyColumns.addAll(leftSourceTableMetadata.getClusteringKeyNames()); // 添加聚簇键列名

    Set<String> leftNonKeyColumns = new HashSet<>(leftSourceTableMetadata.getColumnNames()); // 获取左侧源表所有列名
    leftNonKeyColumns.removeAll(primaryKeyColumns); // 移除主键列，保留非键列

    Set<String> rightNonKeyColumns = new HashSet<>(rightSourceTableMetadata.getColumnNames()); // 获取右侧源表所有列名
    rightNonKeyColumns.removeAll(primaryKeyColumns); // 移除主键列，保留非键列

    Set<String> conflictingColumns = new HashSet<>(leftNonKeyColumns); // 创建冲突列集合
    conflictingColumns.retainAll(rightNonKeyColumns); // 保留两个源表共有的非键列

    if (!conflictingColumns.isEmpty()) { // 检查是否存在列名冲突
      throw new IllegalArgumentException( // 抛出异常，存在列名冲突
          CoreError.VIRTUAL_TABLE_SOURCE_TABLES_HAVE_CONFLICTING_COLUMN_NAMES.buildMessage(
              ScalarDbUtils.getFullTableName(leftSourceNamespace, leftSourceTable),
              ScalarDbUtils.getFullTableName(rightSourceNamespace, rightSourceTable),
              conflictingColumns));
    }

    // Check that virtual tables are not used as sources
    Optional<VirtualTableInfo> leftSourceTableInfo = // 获取左侧源表的虚拟表信息
        getVirtualTableInfo(leftSourceNamespace, leftSourceTable);
    if (leftSourceTableInfo.isPresent()) { // 检查左侧源表是否为虚拟表
      throw new IllegalArgumentException( // 抛出异常，不允许使用虚拟表作为源表
          CoreError.VIRTUAL_TABLE_CANNOT_USE_VIRTUAL_TABLE_AS_SOURCE.buildMessage(
              ScalarDbUtils.getFullTableName(leftSourceNamespace, leftSourceTable)));
    }

    Optional<VirtualTableInfo> rightSourceTableInfo = // 获取右侧源表的虚拟表信息
        getVirtualTableInfo(rightSourceNamespace, rightSourceTable);
    if (rightSourceTableInfo.isPresent()) { // 检查右侧源表是否为虚拟表
      throw new IllegalArgumentException( // 抛出异常，不允许使用虚拟表作为源表
          CoreError.VIRTUAL_TABLE_CANNOT_USE_VIRTUAL_TABLE_AS_SOURCE.buildMessage(
              ScalarDbUtils.getFullTableName(rightSourceNamespace, rightSourceTable)));
    }

    try {
      admin.createVirtualTable( // 调用底层存储管理器创建虚拟表
          namespace,
          table,
          leftSourceNamespace,
          leftSourceTable,
          rightSourceNamespace,
          rightSourceTable,
          joinType,
          options);
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.CREATING_VIRTUAL_TABLE_FAILED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table),
              ScalarDbUtils.getFullTableName(leftSourceNamespace, leftSourceTable),
              ScalarDbUtils.getFullTableName(rightSourceNamespace, rightSourceTable)),
          e);
    }
  }

  @Override
  public Optional<VirtualTableInfo> getVirtualTableInfo(String namespace, String table) // 获取虚拟表信息，包含源表和连接类型等元数据
      throws ExecutionException {
    if (!tableExists(namespace, table)) { // 检查表是否存在
      throw new IllegalArgumentException( // 抛出异常，表不存在
          CoreError.TABLE_NOT_FOUND.buildMessage(ScalarDbUtils.getFullTableName(namespace, table)));
    }

    try {
      return admin.getVirtualTableInfo(namespace, table); // 调用底层存储管理器获取虚拟表信息
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 重新抛出包装后的异常
          CoreError.GETTING_VIRTUAL_TABLE_INFO_FAILED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table)),
          e);
    }
  }

  @Override
  public void close() { // 关闭存储管理器，释放资源
    admin.close(); // 调用底层存储管理器的关闭方法
  }

  private boolean isTypeConversionValid(DataType from, DataType to) { // 验证数据类型转换是否有效，定义ScalarDB支持的类型转换规则
    if (from == to) { // 检查源类型和目标类型是否相同
      return true; // 类型相同，转换有效
    }
    switch (from) { // 根据源类型判断可转换的目标类型
      case BOOLEAN: // 布尔类型只能转换为文本
      case BIGINT: // 长整型只能转换为文本
      case DOUBLE: // 双精度浮点型只能转换为文本
      case BLOB: // 二进制大对象只能转换为文本
      case DATE: // 日期类型只能转换为文本
      case TIME: // 时间类型只能转换为文本
      case TIMESTAMP: // 时间戳类型只能转换为文本
      case TIMESTAMPTZ: // 带时区的时间戳只能转换为文本
        return to == DataType.TEXT; // 只能转换为TEXT类型
      case INT: // 整型可以转换为长整型或文本
        return to == DataType.BIGINT || to == DataType.TEXT; // 支持BIGINT和TEXT转换
      case FLOAT: // 单精度浮点型可以转换为双精度浮点型或文本
        return to == DataType.DOUBLE || to == DataType.TEXT; // 支持DOUBLE和TEXT转换
      case TEXT: // 文本类型不能转换为其他类型
        return false; // 不支持从TEXT转换
      default: // 遇到未知数据类型
        throw new AssertionError("Unknown data type: " + from); // 抛出断言错误
    }
  }
}
