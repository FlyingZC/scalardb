package com.scalar.db.api;

import com.scalar.db.common.CoreError;
import com.scalar.db.exception.storage.ExecutionException;
import java.util.Map;

/** An administrative interface for the replication feature. */
public interface ReplicationAdmin { // 复制功能的行政管理接口，提供复制相关数据库表的管理操作

  /**
   * Creates the replication-related namespace and tables in the replication database.
   * 在复制数据库中创建复制相关的命名空间和表
   *
   * @param options options to create namespace and tables
   * 创建命名空间和表的配置选项，例如存储引擎参数、副本因子等
   * @throws ExecutionException if the operation fails
   * 如果操作失败则抛出执行异常
   */
  default void createReplicationTables(Map<String, String> options) throws ExecutionException { // 使用指定选项创建复制表
    throw new UnsupportedOperationException(CoreError.REPLICATION_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示复制功能未启用
  }

  /**
   * Creates the replication-related namespace and tables in the replication database.
   * 在复制数据库中创建复制相关的命名空间和表
   *
   * @param ifNotExist if set to true, the replication-related namespace and tables will be created
   *     only if they do not exist. If set to false, it will throw an exception if they already
   *     exist
   * 如果设置为true，仅当复制相关的命名空间和表不存在时才创建；如果设置为false，当它们已存在时将抛出异常
   * @param options options to create namespace and tables
   * 创建命名空间和表的配置选项
   * @throws IllegalArgumentException if the replication-related namespace or tables already exist
   *     and ifNotExist is set to false
   * 如果复制相关的命名空间或表已存在且ifNotExist设置为false，则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * 如果操作失败则抛出执行异常
   */
  default void createReplicationTables(boolean ifNotExist, Map<String, String> options) // 根据是否已存在条件创建复制表
      throws ExecutionException {
    throw new UnsupportedOperationException(CoreError.REPLICATION_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示复制功能未启用
  }

  /**
   * Creates the replication-related namespace and tables in the replication database.
   * 在复制数据库中创建复制相关的命名空间和表
   *
   * @param ifNotExist if set to true, the replication-related namespace and tables will be created
   *     only if they do not exist. If set to false, it will throw an exception if they already
   *     exist
   * 如果设置为true，仅当复制相关的命名空间和表不存在时才创建；如果设置为false，当它们已存在时将抛出异常
   * @throws IllegalArgumentException if the replication-related namespace or tables already exist
   *     and ifNotExist is set to false
   * 如果复制相关的命名空间或表已存在且ifNotExist设置为false，则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * 如果操作失败则抛出执行异常
   */
  default void createReplicationTables(boolean ifNotExist) throws ExecutionException { // 根据是否已存在条件创建复制表（使用默认选项）
    throw new UnsupportedOperationException(CoreError.REPLICATION_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示复制功能未启用
  }

  /**
   * Creates the replication-related namespace and tables in the replication database.
   * 在复制数据库中创建复制相关的命名空间和表
   *
   * @throws ExecutionException if the operation fails
   * 如果操作失败则抛出执行异常
   */
  default void createReplicationTables() throws ExecutionException { // 创建复制表（使用默认选项，不检查是否已存在）
    throw new UnsupportedOperationException(CoreError.REPLICATION_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示复制功能未启用
  }

  /**
   * Drops the replication-related namespace and tables in the replication database.
   * 删除复制数据库中复制相关的命名空间和表
   *
   * @throws IllegalArgumentException if the replication-related tables do not exist
   * 如果复制相关的表不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * 如果操作失败则抛出执行异常
   */
  default void dropReplicationTables() throws ExecutionException { // 删除复制表（如果不存在则抛出异常）
    throw new UnsupportedOperationException(CoreError.REPLICATION_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示复制功能未启用
  }

  /**
   * Drops the replication-related namespace and tables in the replication database.
   * 删除复制数据库中复制相关的命名空间和表
   *
   * @param ifExist if set to true, the replication-related namespace and tables will be dropped
   *     only if they exist. If set to false, it will throw an exception if they do not exist
   * 如果设置为true，仅当复制相关的命名空间和表存在时才删除；如果设置为false，当它们不存在时将抛出异常
   * @throws IllegalArgumentException if the replication-related tables do not exist if ifExist is
   *     set to false
   * 如果复制相关的表不存在且ifExist设置为false，则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * 如果操作失败则抛出执行异常
   */
  default void dropReplicationTables(boolean ifExist) throws ExecutionException { // 根据是否存在条件删除复制表
    throw new UnsupportedOperationException(CoreError.REPLICATION_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示复制功能未启用
  }

  /**
   * Truncates the replication-related tables in the replication database.
   * 清空复制数据库中复制相关的表（删除所有数据但保留表结构）
   *
   * @throws IllegalArgumentException if the replication-related tables do not exist
   * 如果复制相关的表不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * 如果操作失败则抛出执行异常
   */
  default void truncateReplicationTables() throws ExecutionException { // 清空复制表（删除所有数据）
    throw new UnsupportedOperationException(CoreError.REPLICATION_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示复制功能未启用
  }

  /**
   * Repairs the replication-related tables in the replication database which may be in an unknown
   * state.
   * 修复复制数据库中可能处于未知状态的复制相关表
   *
   * @param options options to repair
   * 修复操作的配置选项，例如修复策略、超时设置等
   * @throws IllegalArgumentException if the replication-related tables do not exist
   * 如果复制相关的表不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * 如果操作失败则抛出执行异常
   */
  default void repairReplicationTables(Map<String, String> options) throws ExecutionException { // 修复可能处于异常状态的复制表
    throw new UnsupportedOperationException(CoreError.REPLICATION_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示复制功能未启用
  }

  /**
   * Checks whether all the replication-related tables exist in the replication database.
   * 检查复制数据库中是否存在所有复制相关的表
   *
   * @return true if all the replication-related tables exist, false otherwise
   * 如果所有复制相关的表都存在则返回true，否则返回false
   * @throws ExecutionException if the operation fails
   * 如果操作失败则抛出执行异常
   */
  default boolean replicationTablesExist() throws ExecutionException { // 检查复制表是否存在
    throw new UnsupportedOperationException(CoreError.REPLICATION_NOT_ENABLED.buildMessage()); // 抛出不支持操作异常，提示复制功能未启用
  }
}