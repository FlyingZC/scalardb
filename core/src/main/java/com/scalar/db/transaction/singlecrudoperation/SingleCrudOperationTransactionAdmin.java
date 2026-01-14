package com.scalar.db.transaction.singlecrudoperation;

import com.google.common.annotations.VisibleForTesting;
import com.google.inject.Inject;
import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.DistributedTransactionAdmin;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import com.scalar.db.service.StorageFactory;
import java.util.Map;
import java.util.Set;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class SingleCrudOperationTransactionAdmin implements DistributedTransactionAdmin { // SingleCrudOperationTransactionAdmin是单次CRUD操作事务管理器的Admin接口实现类，它通过委托给底层的DistributedStorageAdmin来提供分布式事务管理功能，采用装饰器模式将事务管理接口转换为存储管理接口，属于scalardb事务模块中的管理组件，主要负责单次CRUD操作场景下的命名空间和表的管理操作

  private final DistributedStorageAdmin distributedStorageAdmin; // distributedStorageAdmin是底层的分布式存储管理器实例，用于执行实际的命名空间和表管理操作，通过依赖注入获取，是整个类的核心委托对象，所有管理操作最终都转发到这个实例上执行

  @Inject
  public SingleCrudOperationTransactionAdmin(DatabaseConfig databaseConfig) { // 构造函数，使用Google Guice的依赖注入注解，接收DatabaseConfig配置对象来初始化事务管理器，通过StorageFactory工厂创建底层的DistributedStorageAdmin实例
    StorageFactory storageFactory = StorageFactory.create(databaseConfig.getProperties()); // 根据数据库配置属性创建StorageFactory工厂实例，用于后续获取存储管理器
    distributedStorageAdmin = storageFactory.getStorageAdmin(); // 从工厂中获取DistributedStorageAdmin实例并赋值给成员变量，完成初始化
  }

  @VisibleForTesting
  SingleCrudOperationTransactionAdmin(DistributedStorageAdmin distributedStorageAdmin) { // 测试专用的构造函数，使用@VisibleForTesting注解，允许直接传入DistributedStorageAdmin实例，便于单元测试时注入mock对象
    this.distributedStorageAdmin = distributedStorageAdmin; // 将传入的DistributedStorageAdmin实例赋值给成员变量，完成初始化
  }

  @Override
  public void createNamespace(String namespace, Map<String, String> options) // 创建命名空间方法，接收命名空间名称和可选配置参数，直接委托给底层的DistributedStorageAdmin执行，是scalardb中命名空间管理的基础操作
      throws ExecutionException {
    distributedStorageAdmin.createNamespace(namespace, options); // 调用底层存储管理器的createNamespace方法，执行实际的命名空间创建操作
  }

  @Override
  public void createTable( // 创建表方法，接收命名空间名称、表名称、表元数据和可选配置参数，直接委托给底层的DistributedStorageAdmin执行，是scalardb中表管理的基础操作
      String namespace, String table, TableMetadata metadata, Map<String, String> options)
      throws ExecutionException {
    distributedStorageAdmin.createTable(namespace, table, metadata, options); // 调用底层存储管理器的createTable方法，执行实际的表创建操作
  }

  @Override
  public void dropTable(String namespace, String table) throws ExecutionException { // 删除表方法，接收命名空间名称和表名称，直接委托给底层的DistributedStorageAdmin执行，用于删除指定的表
    distributedStorageAdmin.dropTable(namespace, table); // 调用底层存储管理器的dropTable方法，执行实际的表删除操作
  }

  @Override
  public void dropNamespace(String namespace) throws ExecutionException { // 删除命名空间方法，接收命名空间名称，直接委托给底层的DistributedStorageAdmin执行，用于删除指定的命名空间
    distributedStorageAdmin.dropNamespace(namespace); // 调用底层存储管理器的dropNamespace方法，执行实际的命名空间删除操作
  }

  @Override
  public void truncateTable(String namespace, String table) throws ExecutionException { // 清空表方法，接收命名空间名称和表名称，直接委托给底层的DistributedStorageAdmin执行，用于清空指定表的所有数据但保留表结构
    distributedStorageAdmin.truncateTable(namespace, table); // 调用底层存储管理器的truncateTable方法，执行实际的表清空操作
  }

  @Override
  public void createIndex( // 创建索引方法，接收命名空间名称、表名称、列名称和可选配置参数，直接委托给底层的DistributedStorageAdmin执行，用于在指定列上创建索引以提升查询性能
      String namespace, String table, String columnName, Map<String, String> options)
      throws ExecutionException {
    distributedStorageAdmin.createIndex(namespace, table, columnName, options); // 调用底层存储管理器的createIndex方法，执行实际的索引创建操作
  }

  @Override
  public void dropIndex(String namespace, String table, String columnName) // 删除索引方法，接收命名空间名称、表名称和列名称，直接委托给底层的DistributedStorageAdmin执行，用于删除指定列上的索引
      throws ExecutionException {
    distributedStorageAdmin.dropIndex(namespace, table, columnName); // 调用底层存储管理器的dropIndex方法，执行实际的索引删除操作
  }

  @Override
  public TableMetadata getTableMetadata(String namespace, String table) throws ExecutionException { // 获取表元数据方法，接收命名空间名称和表名称，返回表的元数据信息，直接委托给底层的DistributedStorageAdmin执行，用于查询表的结构信息
    return distributedStorageAdmin.getTableMetadata(namespace, table); // 调用底层存储管理器的getTableMetadata方法，获取并返回表的元数据
  }

  @Override
  public Set<String> getNamespaceTableNames(String namespace) throws ExecutionException { // 获取命名空间下所有表名方法，接收命名空间名称，返回该命名空间下所有表的名称集合，直接委托给底层的DistributedStorageAdmin执行
    return distributedStorageAdmin.getNamespaceTableNames(namespace); // 调用底层存储管理器的getNamespaceTableNames方法，获取并返回命名空间下的表名集合
  }

  @Override
  public boolean namespaceExists(String namespace) throws ExecutionException { // 检查命名空间是否存在方法，接收命名空间名称，返回布尔值表示命名空间是否存在，直接委托给底层的DistributedStorageAdmin执行
    return distributedStorageAdmin.namespaceExists(namespace); // 调用底层存储管理器的namespaceExists方法，返回命名空间是否存在的结果
  }

  @Override
  public void importTable( // 导入表方法，接收命名空间名称、表名称、配置选项和列类型覆盖映射，直接委托给底层的DistributedStorageAdmin执行，用于从现有数据导入创建表
      String namespace,
      String table,
      Map<String, String> options,
      Map<String, DataType> overrideColumnsType)
      throws ExecutionException {
    distributedStorageAdmin.importTable(namespace, table, options, overrideColumnsType); // 调用底层存储管理器的importTable方法，执行实际的表导入操作
  }

  @Override
  public void repairTable( // 修复表方法，接收命名空间名称、表名称、表元数据和配置选项，直接委托给底层的DistributedStorageAdmin执行，用于修复表结构或数据不一致问题
      String namespace, String table, TableMetadata metadata, Map<String, String> options)
      throws ExecutionException {
    distributedStorageAdmin.repairTable(namespace, table, metadata, options); // 调用底层存储管理器的repairTable方法，执行实际的表修复操作
  }

  @Override
  public void addNewColumnToTable( // 向表添加新列方法，接收命名空间名称、表名称、列名称和列数据类型，直接委托给底层的DistributedStorageAdmin执行，用于动态扩展表结构
      String namespace, String table, String columnName, DataType columnType)
      throws ExecutionException {
    distributedStorageAdmin.addNewColumnToTable(namespace, table, columnName, columnType); // 调用底层存储管理器的addNewColumnToTable方法，执行实际的列添加操作
  }

  @Override
  public void dropColumnFromTable(String namespace, String table, String columnName) // 从表删除列方法，接收命名空间名称、表名称和列名称，直接委托给底层的DistributedStorageAdmin执行，用于删除表中的指定列
      throws ExecutionException {
    distributedStorageAdmin.dropColumnFromTable(namespace, table, columnName); // 调用底层存储管理器的dropColumnFromTable方法，执行实际的列删除操作
  }

  @Override
  public void renameColumn( // 重命名表列方法，接收命名空间名称、表名称、旧列名和新列名，直接委托给底层的DistributedStorageAdmin执行，用于修改表中列的名称
      String namespace, String table, String oldColumnName, String newColumnName)
      throws ExecutionException {
    distributedStorageAdmin.renameColumn(namespace, table, oldColumnName, newColumnName); // 调用底层存储管理器的renameColumn方法，执行实际的列重命名操作
  }

  @Override
  public void alterColumnType( // 修改列数据类型方法，接收命名空间名称、表名称、列名称和新的数据类型，直接委托给底层的DistributedStorageAdmin执行，用于修改表中列的数据类型
      String namespace, String table, String columnName, DataType newColumnType)
      throws ExecutionException {
    distributedStorageAdmin.alterColumnType(namespace, table, columnName, newColumnType); // 调用底层存储管理器的alterColumnType方法，执行实际的列类型修改操作
  }

  @Override
  public void renameTable(String namespace, String oldTableName, String newTableName) // 重命名表方法，接收命名空间名称、旧表名和新表名，直接委托给底层的DistributedStorageAdmin执行，用于修改表的名称
      throws ExecutionException {
    distributedStorageAdmin.renameTable(namespace, oldTableName, newTableName); // 调用底层存储管理器的renameTable方法，执行实际的表重命名操作
  }

  @Override
  public Set<String> getNamespaceNames() throws ExecutionException { // 获取所有命名空间名称方法，返回所有命名空间的名称集合，直接委托给底层的DistributedStorageAdmin执行，用于查询系统中的所有命名空间
    return distributedStorageAdmin.getNamespaceNames(); // 调用底层存储管理器的getNamespaceNames方法，获取并返回所有命名空间的名称集合
  }

  @Override
  public void repairNamespace(String namespace, Map<String, String> options) // 修复命名空间方法，接收命名空间名称和配置选项，直接委托给底层的DistributedStorageAdmin执行，用于修复命名空间相关的问题
      throws ExecutionException {
    distributedStorageAdmin.repairNamespace(namespace, options); // 调用底层存储管理器的repairNamespace方法，执行实际的命名空间修复操作
  }

  @Override
  public void upgrade(Map<String, String> options) throws ExecutionException { // 升级方法，接收升级配置选项，直接委托给底层的DistributedStorageAdmin执行，用于执行系统升级操作
    distributedStorageAdmin.upgrade(options); // 调用底层存储管理器的upgrade方法，执行实际的升级操作
  }

  /**
   * {@inheritDoc}
   *
   * <p>Note that it does nothing since the single CRUD operation transactions don't have
   * coordinator tables.
   */
  @Override
  public void createCoordinatorTables(Map<String, String> options) { // 创建协调器表方法，接收配置选项，但由于单次CRUD操作事务不使用协调器表，所以该方法不做任何操作，直接返回
    // Do nothing since the single CRUD operation transactions don't have coordinator tables
  }

  /**
   * {@inheritDoc}
   *
   * <p>Note that it does nothing since the single CRUD operation transactions don't have
   * coordinator tables.
   */
  @Override
  public void dropCoordinatorTables() { // 删除协调器表方法，但由于单次CRUD操作事务不使用协调器表，所以该方法不做任何操作，直接返回
    // Do nothing since the single CRUD operation transactions don't have coordinator tables
  }

  /**
   * {@inheritDoc}
   *
   * <p>Note that it does nothing since the single CRUD operation transactions don't have
   * coordinator tables.
   */
  @Override
  public void truncateCoordinatorTables() { // 清空协调器表方法，但由于单次CRUD操作事务不使用协调器表，所以该方法不做任何操作，直接返回
    // Do nothing since the single CRUD operation transactions don't have coordinator tables
  }

  /**
   * {@inheritDoc}
   *
   * <p>Note that it always returns true since the single CRUD operation transactions don't have
   * coordinator tables.
   */
  @Override
  public boolean coordinatorTablesExist() { // 检查协调器表是否存在方法，但由于单次CRUD操作事务不使用协调器表，所以该方法始终返回true，表示协调器表"存在"
    // Always return true since the single CRUD operation transactions don't have coordinator tables
    return true; // 始终返回true，因为单次CRUD操作事务不需要协调器表
  }

  /**
   * {@inheritDoc}
   *
   * <p>Note that it does nothing since the single CRUD operation transactions don't have
   * coordinator tables.
   */
  @Override
  public void repairCoordinatorTables(Map<String, String> options) { // 修复协调器表方法，接收配置选项，但由于单次CRUD操作事务不使用协调器表，所以该方法不做任何操作，直接返回
    // Do nothing since the single CRUD operation transactions don't have coordinator tables
  }

  @Override
  public void close() { // 关闭方法，用于释放资源，直接委托给底层的DistributedStorageAdmin执行，关闭底层存储管理器并释放相关资源
    distributedStorageAdmin.close(); // 调用底层存储管理器的close方法，执行实际的关闭和资源释放操作
  }
}