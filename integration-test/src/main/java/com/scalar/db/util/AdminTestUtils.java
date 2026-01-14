package com.scalar.db.util;

import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.service.StorageFactory;
import com.scalar.db.transaction.consensuscommit.ConsensusCommitConfig;
import com.scalar.db.transaction.consensuscommit.Coordinator;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Properties;

/** Utility class used to delete or truncate the metadata table. */
public abstract class AdminTestUtils { // 抽象工具类，用于在集成测试中管理元数据表和命名空间，提供删除、截断、检查等操作，支持协调器表的特殊处理

  private final Properties coordinatorStorageProperties; // 协调器存储配置属性，用于创建协调器表的存储连接，包含数据库连接信息和配置参数

  @SuppressFBWarnings("EI_EXPOSE_REP2")
  public AdminTestUtils(Properties coordinatorStorageProperties) { // 构造函数，初始化协调器存储配置属性，用于后续创建存储连接
    this.coordinatorStorageProperties = coordinatorStorageProperties; // 将传入的协调器存储配置属性赋值给成员变量
  }

  /**
   * Deletes the namespaces table.
   *
   * @throws Exception if an error occurs
   */
  public abstract void dropNamespacesTable() throws Exception; // 抽象方法，删除命名空间表，用于清理测试环境中的命名空间元数据

  /**
   * Deletes the metadata table.
   *
   * @throws Exception if an error occurs
   */
  public abstract void dropMetadataTable() throws Exception; // 抽象方法，删除元数据表，用于清理测试环境中的表元数据

  /**
   * Truncates the namespaces table.
   *
   * @throws Exception if an error occurs
   */
  public abstract void truncateNamespacesTable() throws Exception; // 抽象方法，截断命名空间表（清空数据但保留表结构），用于重置测试环境

  /**
   * Truncates the metadata table.
   *
   * @throws Exception if an error occurs
   */
  public abstract void truncateMetadataTable() throws Exception; // 抽象方法，截断元数据表（清空数据但保留表结构），用于重置测试环境

  /**
   * Modifies the metadata the table in a way that it will fail if the metadata are parsed.
   *
   * @param namespace a namespace
   * @param table a table
   * @throws Exception if an error occurs
   */
  public abstract void corruptMetadata(String namespace, String table) throws Exception; // 抽象方法，损坏指定表的元数据，使其在解析时失败，用于测试元数据错误处理逻辑

  /**
   * Deletes the metadata for the specified table.
   *
   * @param namespace the namespace
   * @param table the table name
   * @throws Exception if an error occurs
   */
  public abstract void deleteMetadata(String namespace, String table) throws Exception; // 抽象方法，删除指定表的元数据，用于测试元数据缺失场景

  /**
   * Returns whether the table and the table metadata for the coordinator tables are present or not.
   *
   * @return whether the table and the table metadata for the coordinator tables are present or not
   * @throws Exception if an error occurs
   */
  public boolean areTableAndMetadataForCoordinatorTablesPresent() throws Exception { // 检查协调器表及其元数据是否存在，用于验证协调器表的状态
    String coordinatorNamespace = // 获取协调器命名空间，用于定位协调器表
        new ConsensusCommitConfig(new DatabaseConfig(coordinatorStorageProperties)) // 创建共识提交配置对象，用于解析协调器相关配置
            .getCoordinatorNamespace() // 从配置中获取协调器命名空间
            .orElse(Coordinator.NAMESPACE); // 如果配置中没有指定，则使用默认的协调器命名空间
    String coordinatorTable = Coordinator.TABLE; // 获取协调器表名，用于定位协调器表
    if (!tableExists(coordinatorNamespace, coordinatorTable)) { // 检查协调器表是否存在
      return false; // 如果表不存在，返回false
    }
    // Use the DistributedStorageAdmin instead of the DistributedTransactionAdmin because the latter
    // expects the table to hold transaction table metadata columns which is not the case for the
    // coordinator table
    DistributedStorageAdmin storageAdmin = // 创建分布式存储管理器，用于访问底层存储
        StorageFactory.create(coordinatorStorageProperties).getStorageAdmin(); // 从存储工厂创建存储管理器
    TableMetadata tableMetadata = // 获取表的元数据信息
        storageAdmin.getTableMetadata(coordinatorNamespace, coordinatorTable); // 从存储中读取指定表的元数据
    storageAdmin.close(); // 关闭存储管理器连接，释放资源

    if (tableMetadata == null) { // 检查元数据是否为空
      return false; // 如果元数据为空，返回false
    }
    return tableMetadata.equals(Coordinator.TABLE_METADATA); // 比较元数据是否与协调器表的标准元数据一致
  }

  /**
   * Drop the namespace but do not delete its metadata
   *
   * @param namespace a namespace
   * @throws Exception if an error occurs
   */
  public abstract void dropNamespace(String namespace) throws Exception; // 抽象方法，删除命名空间但不删除其元数据，用于测试元数据与命名空间分离的场景

  /**
   * Verify if the namespace exists in the underlying storage. It does not check the ScalarDB
   * metadata.
   *
   * @param namespace a namespace
   * @return true if the namespace exists or if the storage does not have the concept of namespace,
   *     false otherwise
   * @throws Exception if an error occurs
   */
  public abstract boolean namespaceExists(String namespace) throws Exception; // 抽象方法，验证命名空间在底层存储中是否存在，不检查ScalarDB元数据

  /**
   * Check if the table exists in the underlying storage.
   *
   * @param namespace a namespace
   * @param table a table
   * @return true if the table exists, false otherwise
   * @throws Exception if an error occurs
   */
  public abstract boolean tableExists(String namespace, String table) throws Exception; // 抽象方法，检查表在底层存储中是否存在

  /**
   * Drops the table in the underlying storage.
   *
   * @param namespace a namespace
   * @param table a table
   * @throws Exception if an errors occurs
   */
  public abstract void dropTable(String namespace, String table) throws Exception; // 抽象方法，在底层存储中删除表

  /**
   * Closes connections to the storage
   *
   * @throws Exception if an error occurs
   */
  public abstract void close() throws Exception; // 抽象方法，关闭到存储的连接，释放资源
}
