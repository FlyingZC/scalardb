package com.scalar.db.transaction.consensuscommit; // 基于共识提交协议的分布式事务管理器配置类，负责解析和管理共识提交事务的所有配置参数

import static com.scalar.db.config.ConfigUtils.getBoolean; // 导入获取布尔类型配置值的工具方法
import static com.scalar.db.config.ConfigUtils.getInt; // 导入获取整数类型配置值的工具方法
import static com.scalar.db.config.ConfigUtils.getString; // 导入获取字符串类型配置值的工具方法

import com.scalar.db.config.DatabaseConfig; // 导入数据库配置基类，提供基础配置访问
import com.scalar.db.storage.jdbc.JdbcConfig; // 导入JDBC存储配置类，用于识别JDBC存储类型
import com.scalar.db.storage.multistorage.MultiStorageConfig; // 导入多存储配置类，用于识别多存储类型
import java.util.Locale; // 导入Locale类，用于字符串大小写转换
import java.util.Optional; // 导入Optional类，用于包装可能为null的返回值
import java.util.Properties; // 导入Properties类，用于存储配置键值对
import javax.annotation.Nullable; // 导入Nullable注解，标记可能为null的字段
import javax.annotation.concurrent.Immutable; // 导入Immutable注解，标记类为不可变对象
import org.slf4j.Logger; // 导入SLF4J日志接口
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂类

@Immutable // 标记此类为不可变对象，确保配置在创建后不会被修改，保证线程安全
public class ConsensusCommitConfig { // 共识提交事务配置类，负责解析和管理基于共识提交协议的分布式事务的所有配置参数，包括隔离级别、并行执行、异步提交、组提交等核心功能配置
  private static final Logger logger = LoggerFactory.getLogger(ConsensusCommitConfig.class); // 创建SLF4J日志记录器实例，用于记录配置解析过程中的警告和错误信息

  public static final String TRANSACTION_MANAGER_NAME = "consensus-commit"; // 定义事务管理器名称常量，用于识别使用共识提交协议的事务管理器
  public static final String PREFIX = DatabaseConfig.PREFIX + "consensus_commit."; // 定义共识提交配置前缀常量，所有相关配置项都以此前缀开头
  public static final String ISOLATION_LEVEL = PREFIX + "isolation_level"; // 定义隔离级别配置项键名，用于控制事务的隔离级别（如SNAPSHOT或SERIALIZABLE）
  public static final String COORDINATOR_NAMESPACE = PREFIX + "coordinator.namespace"; // 定义协调器命名空间配置项键名，用于指定协调器元数据存储的命名空间

  public static final String PARALLEL_EXECUTOR_COUNT = PREFIX + "parallel_executor_count"; // 定义并行执行器数量配置项键名，用于控制并行执行任务的线程池大小
  public static final String PARALLEL_PREPARATION_ENABLED = PREFIX + "parallel_preparation.enabled"; // 定义是否启用并行准备阶段配置项键名，控制事务准备阶段是否并行执行
  public static final String PARALLEL_VALIDATION_ENABLED = PREFIX + "parallel_validation.enabled"; // 定义是否启用并行验证阶段配置项键名，控制事务验证阶段是否并行执行
  public static final String PARALLEL_COMMIT_ENABLED = PREFIX + "parallel_commit.enabled"; // 定义是否启用并行提交阶段配置项键名，控制事务提交阶段是否并行执行
  public static final String PARALLEL_ROLLBACK_ENABLED = PREFIX + "parallel_rollback.enabled"; // 定义是否启用并行回滚阶段配置项键名，控制事务回滚阶段是否并行执行

  public static final String ASYNC_COMMIT_ENABLED = PREFIX + "async_commit.enabled"; // 定义是否启用异步提交配置项键名，控制事务提交是否异步执行以提高吞吐量
  public static final String ASYNC_ROLLBACK_ENABLED = PREFIX + "async_rollback.enabled"; // 定义是否启用异步回滚配置项键名，控制事务回滚是否异步执行

  public static final String COORDINATOR_WRITE_OMISSION_ON_READ_ONLY_ENABLED = // 定义是否在只读事务中省略协调器写入配置项键名，用于优化只读事务性能
      PREFIX + "coordinator.write_omission_on_read_only.enabled";
  public static final String ONE_PHASE_COMMIT_ENABLED = PREFIX + "one_phase_commit.enabled"; // 定义是否启用单阶段提交配置项键名，当只涉及一个分区时可跳过准备阶段直接提交
  public static final String PARALLEL_IMPLICIT_PRE_READ = // 定义是否启用并行隐式预读配置项键名，控制验证阶段的隐式预读操作是否并行执行
      PREFIX + "parallel_implicit_pre_read.enabled";
  public static final String INCLUDE_METADATA_ENABLED = PREFIX + "include_metadata.enabled"; // 定义是否包含元数据配置项键名，用于控制结果中是否包含事务元数据

  public static final String COORDINATOR_GROUP_COMMIT_PREFIX = PREFIX + "coordinator.group_commit."; // 定义协调器组提交配置前缀常量，所有组提交相关配置都此前缀开头
  public static final String COORDINATOR_GROUP_COMMIT_ENABLED = // 定义是否启用协调器组提交配置项键名，组提交可以批量提交多个事务以提高性能
      COORDINATOR_GROUP_COMMIT_PREFIX + "enabled";
  public static final String COORDINATOR_GROUP_COMMIT_SLOT_CAPACITY = // 定义组提交槽位容量配置项键名，控制每个组提交槽位可以容纳的事务数量
      COORDINATOR_GROUP_COMMIT_PREFIX + "slot_capacity";
  public static final String COORDINATOR_GROUP_COMMIT_GROUP_SIZE_FIX_TIMEOUT_MILLIS = // 定义组大小固定超时时间配置项键名，当组达到目标大小后等待此时间后强制提交
      COORDINATOR_GROUP_COMMIT_PREFIX + "group_size_fix_timeout_millis";
  public static final String COORDINATOR_GROUP_COMMIT_DELAYED_SLOT_MOVE_TIMEOUT_MILLIS = // 定义延迟槽位移动超时时间配置项键名，控制槽位延迟移动到下一组的时间限制
      COORDINATOR_GROUP_COMMIT_PREFIX + "delayed_slot_move_timeout_millis";
  public static final String COORDINATOR_GROUP_COMMIT_OLD_GROUP_ABORT_TIMEOUT_MILLIS = // 定义旧组中止超时时间配置项键名，超过此时间未提交的旧组将被中止
      COORDINATOR_GROUP_COMMIT_PREFIX + "old_group_abort_timeout_millis";
  public static final String COORDINATOR_GROUP_COMMIT_TIMEOUT_CHECK_INTERVAL_MILLIS = // 定义超时检查间隔配置项键名，控制组提交超时检查任务的执行频率
      COORDINATOR_GROUP_COMMIT_PREFIX + "timeout_check_interval_millis";
  public static final String COORDINATOR_GROUP_COMMIT_METRICS_MONITOR_LOG_ENABLED = // 定义是否启用组提交指标监控日志配置项键名，用于调试和性能分析
      COORDINATOR_GROUP_COMMIT_PREFIX + "metrics_monitor_log_enabled";

  public static final int DEFAULT_PARALLEL_EXECUTOR_COUNT = 128; // 定义默认并行执行器数量常量，用于初始化并行任务执行线程池

  public static final int DEFAULT_COORDINATOR_GROUP_COMMIT_SLOT_CAPACITY = 20; // 定义默认组提交槽位容量常量，每个槽位默认可容纳20个事务
  public static final int DEFAULT_COORDINATOR_GROUP_COMMIT_GROUP_SIZE_FIX_TIMEOUT_MILLIS = 40; // 定义默认组大小固定超时时间常量（40毫秒），用于快速提交已满的组
  public static final int DEFAULT_COORDINATOR_GROUP_COMMIT_DELAYED_SLOT_MOVE_TIMEOUT_MILLIS = 1200; // 定义默认延迟槽位移动超时时间常量（1.2秒），控制槽位在组间的移动延迟
  public static final int DEFAULT_COORDINATOR_GROUP_COMMIT_OLD_GROUP_ABORT_TIMEOUT_MILLIS = 60000; // 定义默认旧组中止超时时间常量（60秒），超过此时间未提交的旧组将被中止
  public static final int DEFAULT_COORDINATOR_GROUP_COMMIT_TIMEOUT_CHECK_INTERVAL_MILLIS = 20; // 定义默认超时检查间隔常量（20毫秒），控制超时检查任务的执行频率

  private final Isolation isolation; // 存储事务隔离级别字段，定义事务的隔离程度（SNAPSHOT或SERIALIZABLE）
  @Nullable private final String coordinatorNamespace; // 存储协调器命名空间字段，可为null，用于指定协调器元数据存储的命名空间

  private final int parallelExecutorCount; // 存储并行执行器数量字段，控制并行任务执行线程池的大小
  private final boolean parallelPreparationEnabled; // 存储是否启用并行准备阶段标志字段，控制事务准备阶段是否并行执行
  private final boolean parallelValidationEnabled; // 存储是否启用并行验证阶段标志字段，控制事务验证阶段是否并行执行
  private final boolean parallelCommitEnabled; // 存储是否启用并行提交阶段标志字段，控制事务提交阶段是否并行执行
  private final boolean parallelRollbackEnabled; // 存储是否启用并行回滚阶段标志字段，控制事务回滚阶段是否并行执行
  private final boolean asyncCommitEnabled; // 存储是否启用异步提交标志字段，控制事务提交是否异步执行以提高吞吐量
  private final boolean asyncRollbackEnabled; // 存储是否启用异步回滚标志字段，控制事务回滚是否异步执行

  private final boolean coordinatorWriteOmissionOnReadOnlyEnabled; // 存储是否在只读事务中省略协调器写入标志字段，用于优化只读事务性能
  private final boolean onePhaseCommitEnabled; // 存储是否启用单阶段提交标志字段，当只涉及一个分区时可跳过准备阶段直接提交
  private final boolean parallelImplicitPreReadEnabled; // 存储是否启用并行隐式预读标志字段，控制验证阶段的隐式预读操作是否并行执行
  private final boolean includeMetadataEnabled; // 存储是否包含元数据标志字段，用于控制结果中是否包含事务元数据

  private final boolean coordinatorGroupCommitEnabled; // 存储是否启用协调器组提交标志字段，组提交可以批量提交多个事务以提高性能
  private final int coordinatorGroupCommitSlotCapacity; // 存储组提交槽位容量字段，控制每个组提交槽位可以容纳的事务数量
  private final int coordinatorGroupCommitGroupSizeFixTimeoutMillis; // 存储组大小固定超时时间字段，当组达到目标大小后等待此时间后强制提交
  private final int coordinatorGroupCommitDelayedSlotMoveTimeoutMillis; // 存储延迟槽位移动超时时间字段，控制槽位延迟移动到下一组的时间限制
  private final int coordinatorGroupCommitOldGroupAbortTimeoutMillis; // 存储旧组中止超时时间字段，超过此时间未提交的旧组将被中止
  private final int coordinatorGroupCommitTimeoutCheckIntervalMillis; // 存储超时检查间隔字段，控制组提交超时检查任务的执行频率
  private final boolean coordinatorGroupCommitMetricsMonitorLogEnabled; // 存储是否启用组提交指标监控日志标志字段，用于调试和性能分析

  public ConsensusCommitConfig(DatabaseConfig databaseConfig) { // 构造函数，从数据库配置对象中解析并初始化共识提交事务的所有配置参数
    String transactionManager = databaseConfig.getTransactionManager(); // 从数据库配置中获取事务管理器名称
    if (!transactionManager.equals(TRANSACTION_MANAGER_NAME)) { // 检查事务管理器名称是否为consensus-commit
      throw new IllegalArgumentException( // 如果不是，抛出非法参数异常
          DatabaseConfig.TRANSACTION_MANAGER + " should be '" + TRANSACTION_MANAGER_NAME + "'"); // 提示正确的事务管理器名称
    }

    Properties properties = databaseConfig.getProperties(); // 从数据库配置中获取所有配置属性

    if (properties.containsKey("scalar.db.isolation_level")) { // 检查是否包含旧版隔离级别配置项
      logger.warn( // 记录警告日志，提示该配置项已弃用
          "The property \"scalar.db.isolation_level\" is deprecated and will be removed in 5.0.0. " // 说明弃用信息
              + "Please use \"" // 提示使用新的配置项
              + ISOLATION_LEVEL // 新配置项名称
              + "\" instead"); // 结束警告消息
    }
    isolation = // 解析并设置隔离级别配置，优先使用新配置项，向后兼容旧配置项
        Isolation.valueOf( // 将字符串转换为Isolation枚举值
            getString( // 获取字符串配置值
                    properties, // 从配置属性中获取
                    ISOLATION_LEVEL, // 优先使用新配置项键名
                    getString( // 如果新配置项不存在，尝试获取旧配置项
                        properties, // 从配置属性中获取
                        "scalar.db.isolation_level", // 旧配置项键名，用于向后兼容
                        Isolation.SNAPSHOT.toString())) // 如果都不存在，使用默认值SNAPSHOT
                .toUpperCase(Locale.ROOT)); // 将配置值转换为大写以匹配枚举值
    if (isolation.equals(Isolation.SERIALIZABLE)) { // 如果隔离级别为SERIALIZABLE（可串行化）
      validateCrossPartitionScanConfig(databaseConfig); // 验证跨分区扫描配置，因为在SERIALIZABLE级别下非JDBC数据库的跨分区扫描可能降低隔离级别

      if (properties.containsKey("scalar.db.consensus_commit.serializable_strategy")) { // 检查是否包含已弃用的可串行化策略配置项
        logger.warn( // 记录警告日志，提示该配置项已弃用
            "The property \"scalar.db.consensus_commit.serializable_strategy\" is deprecated and will " // 说明弃用信息
                + "be removed in 5.0.0. The EXTRA_READ strategy is always used for the SERIALIZABLE " // 提示在5.0.0版本中移除
                + "isolation level."); // 说明SERIALIZABLE级别始终使用EXTRA_READ策略
      }
    }

    coordinatorNamespace = getString(properties, COORDINATOR_NAMESPACE, null); // 解析并设置协调器命名空间配置，可为null

    parallelExecutorCount = // 解析并设置并行执行器数量配置
        getInt(properties, PARALLEL_EXECUTOR_COUNT, DEFAULT_PARALLEL_EXECUTOR_COUNT); // 使用默认值128
    parallelPreparationEnabled = getBoolean(properties, PARALLEL_PREPARATION_ENABLED, true); // 解析并设置是否启用并行准备阶段，默认启用
    parallelCommitEnabled = getBoolean(properties, PARALLEL_COMMIT_ENABLED, true); // 解析并设置是否启用并行提交阶段，默认启用

    // Use the value of parallel commit for parallel validation and parallel rollback as default
    // value // 注释说明：使用并行提交的值作为并行验证和并行回滚的默认值
    parallelValidationEnabled = // 解析并设置是否启用并行验证阶段，默认值与并行提交相同
        getBoolean(properties, PARALLEL_VALIDATION_ENABLED, parallelCommitEnabled); // 如果未配置，使用parallelCommitEnabled的值
    parallelRollbackEnabled = // 解析并设置是否启用并行回滚阶段，默认值与并行提交相同
        getBoolean(properties, PARALLEL_ROLLBACK_ENABLED, parallelCommitEnabled); // 如果未配置，使用parallelCommitEnabled的值

    asyncCommitEnabled = getBoolean(properties, ASYNC_COMMIT_ENABLED, false); // 解析并设置是否启用异步提交，默认不启用

    // Use the value of async commit for async rollback as default value // 注释说明：使用异步提交的值作为异步回滚的默认值
    asyncRollbackEnabled = getBoolean(properties, ASYNC_ROLLBACK_ENABLED, asyncCommitEnabled); // 如果未配置，使用asyncCommitEnabled的值

    coordinatorWriteOmissionOnReadOnlyEnabled = // 解析并设置是否在只读事务中省略协调器写入
        getBoolean(properties, COORDINATOR_WRITE_OMISSION_ON_READ_ONLY_ENABLED, true); // 默认启用，用于优化只读事务性能

    onePhaseCommitEnabled = getBoolean(properties, ONE_PHASE_COMMIT_ENABLED, false); // 解析并设置是否启用单阶段提交，默认不启用

    parallelImplicitPreReadEnabled = getBoolean(properties, PARALLEL_IMPLICIT_PRE_READ, true); // 解析并设置是否启用并行隐式预读，默认启用

    includeMetadataEnabled = getBoolean(properties, INCLUDE_METADATA_ENABLED, false); // 解析并设置是否包含元数据，默认不包含

    coordinatorGroupCommitEnabled = getBoolean(properties, COORDINATOR_GROUP_COMMIT_ENABLED, false); // 解析并设置是否启用协调器组提交，默认不启用
    coordinatorGroupCommitSlotCapacity = // 解析并设置组提交槽位容量
        getInt( // 获取整数配置值
            properties, // 从配置属性中获取
            COORDINATOR_GROUP_COMMIT_SLOT_CAPACITY, // 配置项键名
            DEFAULT_COORDINATOR_GROUP_COMMIT_SLOT_CAPACITY); // 使用默认值20
    coordinatorGroupCommitGroupSizeFixTimeoutMillis = // 解析并设置组大小固定超时时间
        getInt( // 获取整数配置值
            properties, // 从配置属性中获取
            COORDINATOR_GROUP_COMMIT_GROUP_SIZE_FIX_TIMEOUT_MILLIS, // 配置项键名
            DEFAULT_COORDINATOR_GROUP_COMMIT_GROUP_SIZE_FIX_TIMEOUT_MILLIS); // 使用默认值40毫秒
    coordinatorGroupCommitDelayedSlotMoveTimeoutMillis = // 解析并设置延迟槽位移动超时时间
        getInt( // 获取整数配置值
            properties, // 从配置属性中获取
            COORDINATOR_GROUP_COMMIT_DELAYED_SLOT_MOVE_TIMEOUT_MILLIS, // 配置项键名
            DEFAULT_COORDINATOR_GROUP_COMMIT_DELAYED_SLOT_MOVE_TIMEOUT_MILLIS); // 使用默认值1200毫秒
    coordinatorGroupCommitOldGroupAbortTimeoutMillis = // 解析并设置旧组中止超时时间
        getInt( // 获取整数配置值
            properties, // 从配置属性中获取
            COORDINATOR_GROUP_COMMIT_OLD_GROUP_ABORT_TIMEOUT_MILLIS, // 配置项键名
            DEFAULT_COORDINATOR_GROUP_COMMIT_OLD_GROUP_ABORT_TIMEOUT_MILLIS); // 使用默认值60000毫秒
    coordinatorGroupCommitTimeoutCheckIntervalMillis = // 解析并设置超时检查间隔
        getInt( // 获取整数配置值
            properties, // 从配置属性中获取
            COORDINATOR_GROUP_COMMIT_TIMEOUT_CHECK_INTERVAL_MILLIS, // 配置项键名
            DEFAULT_COORDINATOR_GROUP_COMMIT_TIMEOUT_CHECK_INTERVAL_MILLIS); // 使用默认值20毫秒
    coordinatorGroupCommitMetricsMonitorLogEnabled = // 解析并设置是否启用组提交指标监控日志
        getBoolean(properties, COORDINATOR_GROUP_COMMIT_METRICS_MONITOR_LOG_ENABLED, false); // 默认不启用
  }

  public Isolation getIsolation() { // 获取事务隔离级别方法，返回当前配置的事务隔离级别
    return isolation; // 返回隔离级别字段值
  }

  public Optional<String> getCoordinatorNamespace() { // 获取协调器命名空间方法，返回Optional包装的命名空间字符串
    return Optional.ofNullable(coordinatorNamespace); // 将可能为null的命名空间包装为Optional返回
  }

  public int getParallelExecutorCount() { // 获取并行执行器数量方法，返回当前配置的并行执行器数量
    return parallelExecutorCount; // 返回并行执行器数量字段值
  }

  public boolean isParallelPreparationEnabled() { // 判断是否启用并行准备阶段方法
    return parallelPreparationEnabled; // 返回并行准备阶段启用标志字段值
  }

  public boolean isParallelValidationEnabled() { // 判断是否启用并行验证阶段方法
    return parallelValidationEnabled; // 返回并行验证阶段启用标志字段值
  }

  public boolean isParallelCommitEnabled() { // 判断是否启用并行提交阶段方法
    return parallelCommitEnabled; // 返回并行提交阶段启用标志字段值
  }

  public boolean isParallelRollbackEnabled() { // 判断是否启用并行回滚阶段方法
    return parallelRollbackEnabled; // 返回并行回滚阶段启用标志字段值
  }

  public boolean isAsyncCommitEnabled() { // 判断是否启用异步提交方法
    return asyncCommitEnabled; // 返回异步提交启用标志字段值
  }

  public boolean isAsyncRollbackEnabled() { // 判断是否启用异步回滚方法
    return asyncRollbackEnabled; // 返回异步回滚启用标志字段值
  }

  public boolean isCoordinatorWriteOmissionOnReadOnlyEnabled() { // 判断是否在只读事务中省略协调器写入方法
    return coordinatorWriteOmissionOnReadOnlyEnabled; // 返回协调器写入省略标志字段值
  }

  public boolean isOnePhaseCommitEnabled() { // 判断是否启用单阶段提交方法
    return onePhaseCommitEnabled; // 返回单阶段提交启用标志字段值
  }

  public boolean isParallelImplicitPreReadEnabled() { // 判断是否启用并行隐式预读方法
    return parallelImplicitPreReadEnabled; // 返回并行隐式预读启用标志字段值
  }

  public boolean isIncludeMetadataEnabled() { // 判断是否包含元数据方法
    return includeMetadataEnabled; // 返回包含元数据标志字段值
  }

  public boolean isCoordinatorGroupCommitEnabled() { // 判断是否启用协调器组提交方法
    return coordinatorGroupCommitEnabled; // 返回协调器组提交启用标志字段值
  }

  public int getCoordinatorGroupCommitSlotCapacity() { // 获取组提交槽位容量方法
    return coordinatorGroupCommitSlotCapacity; // 返回组提交槽位容量字段值
  }

  public int getCoordinatorGroupCommitGroupSizeFixTimeoutMillis() { // 获取组大小固定超时时间方法
    return coordinatorGroupCommitGroupSizeFixTimeoutMillis; // 返回组大小固定超时时间字段值
  }

  public int getCoordinatorGroupCommitDelayedSlotMoveTimeoutMillis() { // 获取延迟槽位移动超时时间方法
    return coordinatorGroupCommitDelayedSlotMoveTimeoutMillis; // 返回延迟槽位移动超时时间字段值
  }

  public int getCoordinatorGroupCommitOldGroupAbortTimeoutMillis() { // 获取旧组中止超时时间方法
    return coordinatorGroupCommitOldGroupAbortTimeoutMillis; // 返回旧组中止超时时间字段值
  }

  public int getCoordinatorGroupCommitTimeoutCheckIntervalMillis() { // 获取超时检查间隔方法
    return coordinatorGroupCommitTimeoutCheckIntervalMillis; // 返回超时检查间隔字段值
  }

  public boolean isCoordinatorGroupCommitMetricsMonitorLogEnabled() { // 判断是否启用组提交指标监控日志方法
    return coordinatorGroupCommitMetricsMonitorLogEnabled; // 返回组提交指标监控日志启用标志字段值
  }

  private void validateCrossPartitionScanConfig(DatabaseConfig databaseConfig) { // 验证跨分区扫描配置方法，检查在SERIALIZABLE隔离级别下使用跨分区扫描的潜在风险
    // It might be better to let each storage have metadata (e.g., linearizable cross-partition scan
    // is supported or not) and check it rather than checking specific storage types. We will
    // revisit here when supporting metadata management in DistributedStorage. // 注释说明：更好的做法是让每个存储拥有元数据（如是否支持线性化跨分区扫描）并检查它，而不是检查特定的存储类型。当在DistributedStorage中支持元数据管理时，我们将重新审视这里。
    if (databaseConfig.getStorage().equals(MultiStorageConfig.STORAGE_NAME)) { // 如果使用多存储配置
      MultiStorageConfig multiStorageConfig = new MultiStorageConfig(databaseConfig); // 创建多存储配置对象
      for (Properties props : multiStorageConfig.getDatabasePropertiesMap().values()) { // 遍历所有子数据库配置
        DatabaseConfig c = new DatabaseConfig(props); // 为每个子配置创建数据库配置对象
        if (!c.getStorage().equals(JdbcConfig.STORAGE_NAME) && c.isCrossPartitionScanEnabled()) { // 如果存储类型不是JDBC且启用了跨分区扫描
          warnCrossPartitionScan(c.getStorage()); // 警告该存储类型在SERIALIZABLE级别下使用跨分区扫描的风险
        }
      }
    } else if (!databaseConfig.getStorage().equals(JdbcConfig.STORAGE_NAME) // 如果使用单存储且存储类型不是JDBC
        && databaseConfig.isCrossPartitionScanEnabled()) { // 且启用了跨分区扫描
      warnCrossPartitionScan(databaseConfig.getStorage()); // 警告该存储类型在SERIALIZABLE级别下使用跨分区扫描的风险
    }
  }

  private void warnCrossPartitionScan(String storageName) { // 警告跨分区扫描风险方法，记录警告日志提示在SERIALIZABLE隔离级别下使用跨分区扫描可能降低隔离级别
    logger.warn( // 记录警告日志
        "Enabling the cross-partition scan for '{}' with the 'SERIALIZABLE' isolation level is not recommended " // 警告在SERIALIZABLE隔离级别下为指定存储启用跨分区扫描不推荐
            + "because transactions could be executed at a lower isolation level (that is, 'SNAPSHOT'). " // 原因是事务可能以较低的隔离级别（即SNAPSHOT）执行
            + "When using non-JDBC databases, use cross-partition scan at your own risk only if consistency does not matter for your transactions.", // 当使用非JDBC数据库时，仅在事务一致性不重要的情况下自行承担风险使用跨分区扫描
        storageName); // 替换警告消息中的存储名称占位符
  }
}
