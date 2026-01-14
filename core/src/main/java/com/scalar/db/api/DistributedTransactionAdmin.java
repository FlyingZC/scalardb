package com.scalar.db.api;

import com.scalar.db.exception.storage.ExecutionException;
import java.util.Collections;
import java.util.Map;

/**
 * An administrative interface for distributed transaction implementations. The user can execute
 * administrative operations with it like createNamespace/createTable/getTableMetadata.
 */
public interface DistributedTransactionAdmin // 分布式事务的管理接口，继承多个管理接口，用于执行分布式事务相关的管理操作
    extends Admin, AuthAdmin, AbacAdmin, ReplicationAdmin, AutoCloseable {

  /**
   * Creates coordinator namespace and tables.
   *
   * @param options options to create namespace and tables
   * @throws IllegalArgumentException if the coordinator namespace already exists or the coordinator
   *     tables already exist
   * @throws ExecutionException if the operation fails
   */
  void createCoordinatorTables(Map<String, String> options) throws ExecutionException; // 创建协调器命名空间和表，用于存储分布式事务的协调元数据

  /**
   * Creates coordinator namespace and tables.
   *
   * @param ifNotExist if set to true, the coordinator namespace and tables will be created only if
   *     they do not exist. If set to false, it will throw an exception if they already exist
   * @param options options to create namespace and tables
   * @throws IllegalArgumentException if the coordinator namespace already exists or the coordinator
   *     tables already exist if ifNotExist is set to false
   * @throws ExecutionException if the operation fails
   */
  default void createCoordinatorTables(boolean ifNotExist, Map<String, String> options) // 根据条件创建协调器命名空间和表，支持ifNotExist参数控制是否在已存在时跳过
      throws ExecutionException {
    if (ifNotExist && coordinatorTablesExist()) { // 如果设置了ifNotExist且协调器表已存在，则直接返回不执行创建
      return; // 跳过创建操作
    }
    createCoordinatorTables(options); // 调用实际的创建方法，传入配置选项
  }

  /**
   * Creates coordinator namespace and tables.
   *
   * @param ifNotExist if set to true, the coordinator namespace and tables will be created only if
   *     they do not exist. If set to false, it will throw an exception if they already exist
   * @throws IllegalArgumentException if the coordinator namespace already exists or the coordinator
   *     tables already exist if ifNotExist is set to false
   * @throws ExecutionException if the operation fails
   */
  default void createCoordinatorTables(boolean ifNotExist) throws ExecutionException { // 根据条件创建协调器命名空间和表，使用空配置选项
    if (ifNotExist && coordinatorTablesExist()) { // 如果设置了ifNotExist且协调器表已存在，则直接返回不执行创建
      return; // 跳过创建操作
    }
    createCoordinatorTables(Collections.emptyMap()); // 调用创建方法，传入空的配置选项Map
  }

  /**
   * Creates coordinator namespace and tables.
   *
   * @throws IllegalArgumentException if the coordinator namespace already exists or the coordinator
   *     tables already exist if ifNotExist is set to false
   * @throws ExecutionException if the operation fails
   */
  default void createCoordinatorTables() throws ExecutionException { // 创建协调器命名空间和表，使用默认的空配置选项
    createCoordinatorTables(Collections.emptyMap()); // 调用创建方法，传入空的配置选项Map
  }

  /**
   * Drops coordinator namespace and tables.
   *
   * @throws IllegalArgumentException if the coordinator tables do not exist
   * @throws ExecutionException if the operation fails
   */
  void dropCoordinatorTables() throws ExecutionException; // 删除协调器命名空间和表，用于清理分布式事务的协调元数据

  /**
   * Drops coordinator namespace and tables.
   *
   * @param ifExist if set to true, the coordinator namespace and tables will be dropped only if
   *     they exist. If set to false, it will throw an exception if they do not exist
   * @throws IllegalArgumentException if the coordinator tables do not exist if ifExist is set to
   *     false
   * @throws ExecutionException if the operation fails
   */
  default void dropCoordinatorTables(boolean ifExist) throws ExecutionException { // 根据条件删除协调器命名空间和表，支持ifExist参数控制是否在不存在时跳过
    if (ifExist && !coordinatorTablesExist()) { // 如果设置了ifExist且协调器表不存在，则直接返回不执行删除
      return; // 跳过删除操作
    }
    dropCoordinatorTables(); // 调用实际的删除方法
  }

  /**
   * Truncates coordinator tables.
   *
   * @throws IllegalArgumentException if the coordinator tables do not exist
   * @throws ExecutionException if the operation fails
   */
  void truncateCoordinatorTables() throws ExecutionException; // 清空协调器表中的所有数据，但保留表结构，用于重置分布式事务状态

  /**
   * Returns true if all the coordinator tables exist.
   *
   * @return true if all the coordinator tables exist, false otherwise
   * @throws ExecutionException if the operation fails
   */
  boolean coordinatorTablesExist() throws ExecutionException; // 检查所有协调器表是否存在，返回布尔值表示检查结果

  /**
   * Repairs coordinator tables which may be in an unknown state.
   *
   * @param options options to repair
   * @throws IllegalArgumentException if the coordinator tables do not exist
   * @throws ExecutionException if the operation fails
   */
  void repairCoordinatorTables(Map<String, String> options) throws ExecutionException; // 修复可能处于未知状态的协调器表，用于恢复分布式事务系统的正常运行

  /** Closes connections to the storage. */
  @Override
  void close(); // 关闭与存储的连接，释放资源，实现AutoCloseable接口的标准方法
}
