package com.scalar.db.service;

import com.google.inject.Inject;
import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.StorageInfo;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.api.VirtualTableInfo;
import com.scalar.db.api.VirtualTableJoinType;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.annotation.concurrent.ThreadSafe;

/** @deprecated As of release 3.5.0. Will be removed in release 5.0.0 */ // 已弃用：自3.5.0版本起弃用，将在5.0.0版本中移除
@Deprecated
@ThreadSafe
public class AdminService implements DistributedStorageAdmin { // 管理服务类：实现分布式存储管理员接口，提供命名空间和表的管理功能，采用委托模式将所有操作委托给内部的DistributedStorageAdmin实例，已标记为线程安全但已弃用

  private final DistributedStorageAdmin admin; // 内部委托的分布式存储管理员实例，所有管理操作最终都由该实例执行，使用final确保线程安全

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：允许直接暴露可变的外部引用
  @Inject
  public AdminService(DistributedStorageAdmin admin) { // 构造函数：通过依赖注入接收DistributedStorageAdmin实例，使用Google Guice框架进行依赖注入管理
    this.admin = admin; // 将注入的DistributedStorageAdmin实例赋值给成员变量，实现委托模式
  }

  @Override
  public void createNamespace(String namespace, Map<String, String> options) // 创建命名空间：在底层存储中创建一个新的命名空间，支持通过options传递额外配置参数
      throws ExecutionException {
    admin.createNamespace(namespace, options); // 委托给内部的DistributedStorageAdmin实例执行实际的命名空间创建操作
  }

  @Override
  public void createTable( // 创建表：在指定命名空间中创建新表，需要提供表的元数据信息和可选配置
      String namespace, String table, TableMetadata metadata, Map<String, String> options) // 参数：命名空间名、表名、表元数据（包含列定义、分区键、聚类键等）、可选配置项
      throws ExecutionException {
    admin.createTable(namespace, table, metadata, options); // 委托给内部的DistributedStorageAdmin实例执行实际的表创建操作
  }

  @Override
  public void dropTable(String namespace, String table) throws ExecutionException { // 删除表：从指定命名空间中删除表及其所有数据，操作不可逆
    admin.dropTable(namespace, table); // 委托给内部的DistributedStorageAdmin实例执行实际的表删除操作
  }

  @Override
  public void dropNamespace(String namespace) throws ExecutionException { // 删除命名空间：删除指定的命名空间及其包含的所有表，操作不可逆
    admin.dropNamespace(namespace); // 委托给内部的DistributedStorageAdmin实例执行实际的命名空间删除操作
  }

  @Override
  public void truncateTable(String namespace, String table) throws ExecutionException { // 清空表：删除指定表中的所有数据但保留表结构，操作不可逆
    admin.truncateTable(namespace, table); // 委托给内部的DistributedStorageAdmin实例执行实际的表清空操作
  }

  @Override
  public void createIndex( // 创建索引：为指定表的列创建索引以加速查询性能
      String namespace, String table, String columnName, Map<String, String> options) // 参数：命名空间名、表名、要创建索引的列名、可选配置项
      throws ExecutionException {
    admin.createIndex(namespace, table, columnName, options); // 委托给内部的DistributedStorageAdmin实例执行实际的索引创建操作
  }

  @Override
  public void dropIndex(String namespace, String table, String columnName) // 删除索引：从指定表中删除指定列的索引
      throws ExecutionException {
    admin.dropIndex(namespace, table, columnName); // 委托给内部的DistributedStorageAdmin实例执行实际的索引删除操作
  }

  @Override
  public TableMetadata getTableMetadata(String namespace, String table) throws ExecutionException { // 获取表元数据：查询并返回指定表的元数据信息，包括列定义、分区键、聚类键、索引等
    return admin.getTableMetadata(namespace, table); // 委托给内部的DistributedStorageAdmin实例执行实际的元数据查询操作并返回结果
  }

  @Override
  public Set<String> getNamespaceTableNames(String namespace) throws ExecutionException { // 获取命名空间中的所有表名：返回指定命名空间下所有表的名称集合
    return admin.getNamespaceTableNames(namespace); // 委托给内部的DistributedStorageAdmin实例执行实际的表名查询操作并返回结果
  }

  @Override
  public boolean namespaceExists(String namespace) throws ExecutionException { // 检查命名空间是否存在：返回布尔值表示指定命名空间是否存在于底层存储中
    return admin.namespaceExists(namespace); // 委托给内部的DistributedStorageAdmin实例执行实际的存在性检查并返回结果
  }

  @Override
  public void repairTable( // 修复表：根据提供的元数据修复表结构，用于处理表结构不一致或损坏的情况
      String namespace, String table, TableMetadata metadata, Map<String, String> options) // 参数：命名空间名、表名、期望的表元数据、可选配置项
      throws ExecutionException {
    admin.repairTable(namespace, table, metadata, options); // 委托给内部的DistributedStorageAdmin实例执行实际的表修复操作
  }

  @Override
  public void addNewColumnToTable( // 向表中添加新列：在现有表中添加一个新的列定义
      String namespace, String table, String columnName, DataType columnType) // 参数：命名空间名、表名、新列的名称、新列的数据类型
      throws ExecutionException {
    admin.addNewColumnToTable(namespace, table, columnName, columnType); // 委托给内部的DistributedStorageAdmin实例执行实际的列添加操作
  }

  @Override
  public void dropColumnFromTable(String namespace, String table, String columnName) // 从表中删除列：从指定表中删除指定的列及其所有数据
      throws ExecutionException {
    admin.dropColumnFromTable(namespace, table, columnName); // 委托给内部的DistributedStorageAdmin实例执行实际的列删除操作
  }

  @Override
  public void renameColumn( // 重命名列：将表中的某个列重命名为新名称
      String namespace, String table, String oldColumnName, String newColumnName) // 参数：命名空间名、表名、原列名、新列名
      throws ExecutionException {
    admin.renameColumn(namespace, table, oldColumnName, newColumnName); // 委托给内部的DistributedStorageAdmin实例执行实际的列重命名操作
  }

  @Override
  public void alterColumnType( // 修改列的数据类型：将表中指定列的数据类型更改为新的类型
      String namespace, String table, String columnName, DataType newColumnType) // 参数：命名空间名、表名、列名、新的数据类型
      throws ExecutionException {
    admin.alterColumnType(namespace, table, columnName, newColumnType); // 委托给内部的DistributedStorageAdmin实例执行实际的列类型修改操作
  }

  @Override
  public void renameTable(String namespace, String oldTableName, String newTableName) // 重命名表：将表从旧名称重命名为新名称
      throws ExecutionException {
    admin.renameTable(namespace, oldTableName, newTableName); // 委托给内部的DistributedStorageAdmin实例执行实际的表重命名操作
  }

  @Override
  public void importTable( // 导入表：从外部数据源导入表数据，支持覆盖列类型映射
      String namespace, // 目标命名空间名
      String table, // 目标表名
      Map<String, String> options, // 导入配置选项
      Map<String, DataType> overrideColumnsType) // 列类型覆盖映射，用于指定导入时某些列的数据类型
      throws ExecutionException {
    admin.importTable(namespace, table, options, overrideColumnsType); // 委托给内部的DistributedStorageAdmin实例执行实际的表导入操作
  }

  @Override
  public Set<String> getNamespaceNames() throws ExecutionException { // 获取所有命名空间名称：返回底层存储中所有命名空间的名称集合
    return admin.getNamespaceNames(); // 委托给内部的DistributedStorageAdmin实例执行实际的命名空间列表查询操作并返回结果
  }

  @Override
  public void repairNamespace(String namespace, Map<String, String> options) // 修复命名空间：修复指定命名空间的配置或结构，用于处理命名空间相关的问题
      throws ExecutionException {
    admin.repairNamespace(namespace, options); // 委托给内部的DistributedStorageAdmin实例执行实际的命名空间修复操作
  }

  @Override
  public void upgrade(Map<String, String> options) throws ExecutionException { // 升级：执行存储系统的升级操作，用于版本迁移或功能更新
    admin.upgrade(options); // 委托给内部的DistributedStorageAdmin实例执行实际的升级操作
  }

  @Override
  public StorageInfo getStorageInfo(String namespace) throws ExecutionException { // 获取存储信息：返回指定命名空间的存储系统信息，包括存储类型、配置等
    return admin.getStorageInfo(namespace); // 委托给内部的DistributedStorageAdmin实例执行实际的存储信息查询操作并返回结果
  }

  @Override
  public void createVirtualTable( // 创建虚拟表：创建一个虚拟表，通过连接两个物理表的数据实现
      String namespace, // 虚拟表所在的命名空间
      String table, // 虚拟表名称
      String leftSourceNamespace, // 左源表的命名空间
      String leftSourceTable, // 左源表名称
      String rightSourceNamespace, // 右源表的命名空间
      String rightSourceTable, // 右源表名称
      VirtualTableJoinType joinType, // 连接类型（如INNER JOIN、LEFT JOIN等）
      Map<String, String> options) // 可选配置项
      throws ExecutionException {
    admin.createVirtualTable( // 委托给内部的DistributedStorageAdmin实例执行实际的虚拟表创建操作
        namespace,
        table,
        leftSourceNamespace,
        leftSourceTable,
        rightSourceNamespace,
        rightSourceTable,
        joinType,
        options);
  }

  @Override
  public Optional<VirtualTableInfo> getVirtualTableInfo(String namespace, String table) // 获取虚拟表信息：查询并返回指定虚拟表的元数据信息，使用Optional包装可能不存在的虚拟表
      throws ExecutionException {
    return admin.getVirtualTableInfo(namespace, table); // 委托给内部的DistributedStorageAdmin实例执行实际的虚拟表信息查询操作并返回结果
  }

  @Override
  public void close() { // 关闭：释放资源，关闭内部的DistributedStorageAdmin实例
    admin.close(); // 委托给内部的DistributedStorageAdmin实例执行实际的资源释放操作
  }
}