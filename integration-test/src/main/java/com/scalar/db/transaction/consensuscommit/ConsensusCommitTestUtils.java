package com.scalar.db.transaction.consensuscommit; // 声明包名，位于 consensuscommit 事务模块下

import static com.scalar.db.transaction.consensuscommit.ConsensusCommitConfig.COORDINATOR_GROUP_COMMIT_DELAYED_SLOT_MOVE_TIMEOUT_MILLIS; // 静态导入：协调器组提交延迟槽移动超时时间配置常量
import static com.scalar.db.transaction.consensuscommit.ConsensusCommitConfig.COORDINATOR_GROUP_COMMIT_ENABLED; // 静态导入：协调器组提交功能启用状态配置常量
import static com.scalar.db.transaction.consensuscommit.ConsensusCommitConfig.COORDINATOR_GROUP_COMMIT_GROUP_SIZE_FIX_TIMEOUT_MILLIS; // 静态导入：协调器组提交组大小固定超时时间配置常量
import static com.scalar.db.transaction.consensuscommit.ConsensusCommitConfig.COORDINATOR_GROUP_COMMIT_METRICS_MONITOR_LOG_ENABLED; // 静态导入：协调器组提交指标监控日志启用状态配置常量
import static com.scalar.db.transaction.consensuscommit.ConsensusCommitConfig.COORDINATOR_GROUP_COMMIT_OLD_GROUP_ABORT_TIMEOUT_MILLIS; // 静态导入：协调器组提交旧组中止超时时间配置常量
import static com.scalar.db.transaction.consensuscommit.ConsensusCommitConfig.COORDINATOR_GROUP_COMMIT_SLOT_CAPACITY; // 静态导入：协调器组提交槽容量配置常量
import static com.scalar.db.transaction.consensuscommit.ConsensusCommitConfig.COORDINATOR_GROUP_COMMIT_TIMEOUT_CHECK_INTERVAL_MILLIS; // 静态导入：协调器组提交超时检查间隔配置常量

import java.util.Properties; // 导入 Java Properties 类，用于管理配置属性

public final class ConsensusCommitTestUtils { // 最终类：ConsensusCommit 测试工具类，提供测试环境下的配置属性加载和命名空间管理功能
  private static final String PROP_CONSENSUS_COMMIT_COORDINATOR_GROUP_COMMIT_ENABLED = // 定义系统属性键：协调器组提交启用状态
      "scalardb.consensus_commit.coordinator.group_commit.enabled"; // 对应的完整属性名称，用于从系统属性中读取值
  private static final String PROP_CONSENSUS_COMMIT_COORDINATOR_GROUP_COMMIT_SLOT_CAPACITY = // 定义系统属性键：协调器组提交槽容量
      "scalardb.consensus_commit.coordinator.group_commit.slot_capacity"; // 对应的完整属性名称，用于从系统属性中读取值
  private static final String // 定义系统属性键：协调器组提交组大小固定超时时间
      PROP_CONSENSUS_COMMIT_COORDINATOR_GROUP_COMMIT_GROUP_SIZE_FIX_TIMEOUT_MILLIS = // 常量名换行续接
          "scalardb.consensus_commit.coordinator.group_commit.group_size_fix_timeout_millis"; // 对应的完整属性名称，用于从系统属性中读取值
  private static final String // 定义系统属性键：协调器组提交延迟槽移动超时时间
      PROP_CONSENSUS_COMMIT_COORDINATOR_GROUP_COMMIT_DELAYED_SLOT_MOVE_TIMEOUT_MILLIS = // 常量名换行续接
          "scalardb.consensus_commit.coordinator.group_commit.delayed_slot_move_timeout_millis"; // 对应的完整属性名称，用于从系统属性中读取值
  private static final String // 定义系统属性键：协调器组提交旧组中止超时时间
      PROP_CONSENSUS_COMMIT_COORDINATOR_GROUP_COMMIT_OLD_GROUP_ABORT_TIMEOUT_MILLIS = // 常量名换行续接
          "scalardb.consensus_commit.coordinator.group_commit.old_group_abort_timeout_millis"; // 对应的完整属性名称，用于从系统属性中读取值
  private static final String // 定义系统属性键：协调器组提交超时检查间隔
      PROP_CONSENSUS_COMMIT_COORDINATOR_GROUP_COMMIT_TIMEOUT_CHECK_INTERVAL_MILLIS = // 常量名换行续接
          "scalardb.consensus_commit.coordinator.group_commit.timeout_check_interval_millis"; // 对应的完整属性名称，用于从系统属性中读取值
  private static final String // 定义系统属性键：协调器组提交指标监控日志启用状态
      PROP_CONSENSUS_COMMIT_COORDINATOR_GROUP_COMMIT_METRICS_MONITOR_LOG_ENABLED = // 常量名换行续接
          "scalardb.consensus_commit.coordinator.group_commit.metrics_monitor_log_enabled"; // 对应的完整属性名称，用于从系统属性中读取值

  private ConsensusCommitTestUtils() {} // 私有构造函数，防止实例化，确保该类只能作为工具类使用

  private static void addProperty( // 私有静态方法：从系统属性中读取值并添加到配置属性集合中
      Properties properties, String systemPropName, String configPropName) { // 参数：目标属性集合、系统属性键名、配置属性键名
    if (System.getProperty(systemPropName) != null) { // 检查系统属性中是否存在指定的属性名
      properties.setProperty(configPropName, System.getProperty(systemPropName)); // 如果存在，则将系统属性的值设置到配置属性集合中，使用配置属性键名
    } // 结束条件判断
  } // 结束方法定义

  public static Properties loadConsensusCommitProperties(Properties properties) { // 公共静态方法：加载 ConsensusCommit 相关的组提交配置属性
    addProperty( // 调用 addProperty 方法添加组提交启用状态配置
        properties, // 目标属性集合
        PROP_CONSENSUS_COMMIT_COORDINATOR_GROUP_COMMIT_ENABLED, // 系统属性键名
        COORDINATOR_GROUP_COMMIT_ENABLED); // 配置属性键名
    addProperty( // 调用 addProperty 方法添加槽容量配置
        properties, // 目标属性集合
        PROP_CONSENSUS_COMMIT_COORDINATOR_GROUP_COMMIT_SLOT_CAPACITY, // 系统属性键名
        COORDINATOR_GROUP_COMMIT_SLOT_CAPACITY); // 配置属性键名
    addProperty( // 调用 addProperty 方法添加组大小固定超时时间配置
        properties, // 目标属性集合
        PROP_CONSENSUS_COMMIT_COORDINATOR_GROUP_COMMIT_GROUP_SIZE_FIX_TIMEOUT_MILLIS, // 系统属性键名
        COORDINATOR_GROUP_COMMIT_GROUP_SIZE_FIX_TIMEOUT_MILLIS); // 配置属性键名
    addProperty( // 调用 addProperty 方法添加延迟槽移动超时时间配置
        properties, // 目标属性集合
        PROP_CONSENSUS_COMMIT_COORDINATOR_GROUP_COMMIT_DELAYED_SLOT_MOVE_TIMEOUT_MILLIS, // 系统属性键名
        COORDINATOR_GROUP_COMMIT_DELAYED_SLOT_MOVE_TIMEOUT_MILLIS); // 配置属性键名
    addProperty( // 调用 addProperty 方法添加旧组中止超时时间配置
        properties, // 目标属性集合
        PROP_CONSENSUS_COMMIT_COORDINATOR_GROUP_COMMIT_OLD_GROUP_ABORT_TIMEOUT_MILLIS, // 系统属性键名
        COORDINATOR_GROUP_COMMIT_OLD_GROUP_ABORT_TIMEOUT_MILLIS); // 配置属性键名
    addProperty( // 调用 addProperty 方法添加超时检查间隔配置
        properties, // 目标属性集合
        PROP_CONSENSUS_COMMIT_COORDINATOR_GROUP_COMMIT_TIMEOUT_CHECK_INTERVAL_MILLIS, // 系统属性键名
        COORDINATOR_GROUP_COMMIT_TIMEOUT_CHECK_INTERVAL_MILLIS); // 配置属性键名
    addProperty( // 调用 addProperty 方法添加指标监控日志启用状态配置
        properties, // 目标属性集合
        PROP_CONSENSUS_COMMIT_COORDINATOR_GROUP_COMMIT_METRICS_MONITOR_LOG_ENABLED, // 系统属性键名
        COORDINATOR_GROUP_COMMIT_METRICS_MONITOR_LOG_ENABLED); // 配置属性键名
    return properties; // 返回更新后的属性集合
  } // 结束方法定义

  public static void addSuffixToCoordinatorNamespace(Properties properties, String suffix) { // 公共静态方法：为协调器命名空间添加后缀，用于测试环境隔离
    String coordinatorNamespace = // 获取当前协调器命名空间
        properties.getProperty(ConsensusCommitConfig.COORDINATOR_NAMESPACE, Coordinator.NAMESPACE); // 从属性中获取，如果不存在则使用默认的 Coordinator.NAMESPACE
    properties.setProperty( // 设置新的协调器命名空间
        ConsensusCommitConfig.COORDINATOR_NAMESPACE, coordinatorNamespace + "_" + suffix); // 在原命名空间后添加下划线和后缀，实现命名空间隔离
  } // 结束方法定义
} // 结束类定义
