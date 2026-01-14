package com.scalar.db.transaction.consensuscommit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import com.scalar.db.api.ConditionBuilder;
import com.scalar.db.api.Consistency;
import com.scalar.db.api.DistributedTransaction;
import com.scalar.db.api.DistributedTransactionCrossPartitionScanIntegrationTestBase;
import com.scalar.db.api.Put;
import com.scalar.db.api.Scan;
import com.scalar.db.exception.transaction.TransactionException;
import java.util.Properties;
import org.junit.jupiter.api.Test;

public abstract class ConsensusCommitCrossPartitionScanIntegrationTestBase extends DistributedTransactionCrossPartitionScanIntegrationTestBase { // ConsensusCommit跨分区扫描集成测试基类，用于验证在分布式事务中使用跨分区扫描时的一致性和冲突检测机制

  @Override
  protected String getTestName() { // 获取测试名称，用于标识当前测试
    return "tx_cross_scan"; // 返回固定的测试名称，标识这是事务跨分区扫描测试
  }

  @Override
  protected final Properties getProperties(String testName) { // 获取测试配置属性，为ConsensusCommit事务管理器提供必要的配置
    Properties properties = new Properties(); // 创建新的Properties对象用于存储配置
    properties.putAll(getProps(testName)); // 将从子类获取的基础配置属性添加到properties中

    // Add testName as a coordinator namespace suffix // 将测试名称作为协调器命名空间的后缀，确保不同测试使用独立的协调器命名空间
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties, testName); // 调用工具类方法为协调器命名空间添加后缀

    return properties; // 返回完整的配置属性
  }

  protected abstract Properties getProps(String testName); // 抽象方法，由子类实现以提供特定存储后端的配置属性

  @Test
  public void scan_PutAndOverlappedCrossPartitionScanGiven_ShouldThrowException() throws TransactionException { // 测试用例：验证当Put操作与跨分区扫描存在重叠时应该抛出异常
    // Arrange // 准备阶段：设置测试数据和环境
    populateRecords(); // 填充测试记录到数据库中
    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务
    Put put = preparePut(10, NUM_TYPES + 1); // 准备一个Put操作，account_id为10，account_type为NUM_TYPES+1
    Scan scan = // 创建一个跨分区扫描操作
        Scan.newBuilder() // 使用Scan构建器创建扫描
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .all() // 选择所有列
            .where(ConditionBuilder.column(ACCOUNT_ID).isLessThanOrEqualToInt(10)) // 设置条件：account_id小于等于10
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
            .build(); // 构建Scan对象

    // Act // 执行阶段：执行事务操作
    Throwable thrown = // 捕获可能抛出的异常
        catchThrowable( // 使用AssertJ的catchThrowable方法捕获异常
            () -> { // 定义要执行的Lambda表达式
              transaction.put(put); // 执行Put操作
              transaction.scan(scan); // 执行跨分区扫描操作
              transaction.commit(); // 尝试提交事务
            });

    // Assert // 断言阶段：验证结果
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常是IllegalArgumentException类型，表示检测到了Put和Scan的冲突
  }

  @Test
  public void scan_PutResultNonOverlappedWithCrossPartitionScanGiven_ShouldThrowException() throws TransactionException { // 测试用例：验证当Put操作的结果与跨分区扫描不重叠时也应该抛出异常（因为ConsensusCommit不允许在事务中同时使用Put和跨分区Scan）
    // Arrange // 准备阶段：设置测试数据和环境
    populateRecords(); // 填充测试记录到数据库中
    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务
    Put put = preparePut(10, NUM_TYPES); // 准备一个Put操作，account_id为10，account_type为NUM_TYPES
    Scan scan = prepareCrossPartitionScan(1, 0, NUM_TYPES - 1); // 准备跨分区扫描，扫描account_id从1开始，account_type从0到NUM_TYPES-1

    // Act // 执行阶段：执行事务操作
    Throwable thrown = // 捕获可能抛出的异常
        catchThrowable( // 使用AssertJ的catchThrowable方法捕获异常
            () -> { // 定义要执行的Lambda表达式
              transaction.put(put); // 执行Put操作
              transaction.scan(scan); // 执行跨分区扫描操作
              transaction.commit(); // 尝试提交事务
            });

    // Assert // 断言阶段：验证结果
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常是IllegalArgumentException类型，表示ConsensusCommit不允许在事务中同时使用Put和跨分区Scan
  }

  @Test
  public void scan_PutResultOverlappedWithCrossPartitionScanGiven_ShouldThrowException() throws TransactionException { // 测试用例：验证当Put操作的结果与跨分区扫描重叠时应该抛出异常
    // Arrange // 准备阶段：设置测试数据和环境
    populateRecords(); // 填充测试记录到数据库中
    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务
    Put put = preparePut(10, NUM_TYPES); // 准备一个Put操作，account_id为10，account_type为NUM_TYPES
    Scan scan = prepareCrossPartitionScan(1, NUM_TYPES, NUM_TYPES); // 准备跨分区扫描，扫描account_id从1开始，account_type为NUM_TYPES，与Put操作重叠

    // Act // 执行阶段：执行事务操作
    Throwable thrown = // 捕获可能抛出的异常
        catchThrowable( // 使用AssertJ的catchThrowable方法捕获异常
            () -> { // 定义要执行的Lambda表达式
              transaction.put(put); // 执行Put操作
              transaction.scan(scan); // 执行跨分区扫描操作
              transaction.commit(); // 尝试提交事务
            });

    // Assert // 断言阶段：验证结果
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常是IllegalArgumentException类型，表示检测到了Put和Scan的冲突
  }

  @Test
  public void scan_PutNonOverlappedWithCrossPartitionScanWithLikeGiven_ShouldNotThrowAnyException() throws TransactionException { // 测试用例：验证当Put操作与使用LIKE条件的跨分区扫描不重叠时不应该抛出异常
    // Arrange // 准备阶段：设置测试数据和环境
    populateRecordsForLike(); // 填充用于LIKE测试的记录到数据库中
    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务
    Put put = preparePut(999, "\\scalar[$]"); // 准备一个Put操作，account_id为999，account_type为转义的scalar[$]
    Scan scan = prepareCrossPartitionScanWithLike(true, "\\_scalar[$]", ""); // 准备使用LIKE条件的跨分区扫描，匹配单个字符

    // Act Assert // 执行并断言阶段
    assertDoesNotThrow( // 断言不应该抛出任何异常
        () -> { // 定义要执行的Lambda表达式
          transaction.put(put); // 执行Put操作
          transaction.scan(scan); // 执行跨分区扫描操作
          transaction.commit(); // 提交事务
        });
  }

  @Test
  public void scan_PutResultOverlappedWithCrossPartitionScanWithLikeGiven_ShouldThrowException() throws TransactionException { // 测试用例：验证当Put操作的结果与使用LIKE条件的跨分区扫描重叠时应该抛出异常
    // Arrange // 准备阶段：设置测试数据和环境
    populateRecordsForLike(); // 填充用于LIKE测试的记录到数据库中
    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务
    Put put = preparePut(999, "\\scalar[$]"); // 准备一个Put操作，account_id为999，account_type为转义的scalar[$]
    Scan scan = prepareCrossPartitionScanWithLike(true, "\\%scalar[$]", ""); // 准备使用LIKE条件的跨分区扫描，匹配任意字符

    // Act // 执行阶段：执行事务操作
    Throwable thrown = // 捕获可能抛出的异常
        catchThrowable( // 使用AssertJ的catchThrowable方法捕获异常
            () -> { // 定义要执行的Lambda表达式
              transaction.put(put); // 执行Put操作
              transaction.scan(scan); // 执行跨分区扫描操作
              transaction.commit(); // 尝试提交事务
            });

    // Assert // 断言阶段：验证结果
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常是IllegalArgumentException类型，表示检测到了Put和Scan的冲突
  }
}
