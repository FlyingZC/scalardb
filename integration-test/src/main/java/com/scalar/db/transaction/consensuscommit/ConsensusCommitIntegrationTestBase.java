package com.scalar.db.transaction.consensuscommit; // 定义包路径,表示该类位于consensuscommit事务模块中

import static org.assertj.core.api.Assertions.assertThat; // 静态导入AssertJ的断言方法,用于测试结果验证
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 静态导入AssertJ的异常断言方法,用于验证异常抛出

import com.scalar.db.api.Delete; // 导入Delete操作类,用于删除记录
import com.scalar.db.api.DistributedTransaction; // 导入分布式事务接口
import com.scalar.db.api.DistributedTransactionIntegrationTestBase; // 导入分布式事务集成测试基类
import com.scalar.db.api.Insert; // 导入Insert操作类,用于插入记录
import com.scalar.db.api.Result; // 导入Result类,用于表示查询结果
import com.scalar.db.api.Update; // 导入Update操作类,用于更新记录
import com.scalar.db.api.Upsert; // 导入Upsert操作类,用于插入或更新记录
import com.scalar.db.exception.transaction.CommitConflictException; // 导入提交冲突异常类
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常基类
import com.scalar.db.io.Key; // 导入Key类,用于表示记录的主键
import java.util.Optional; // 导入Optional类,用于可能为空的值
import java.util.Properties; // 导入Properties类,用于配置属性
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解

public abstract class ConsensusCommitIntegrationTestBase // 定义抽象基类,用于ConsensusCommit集成测试,继承自分布式事务集成测试基类
    extends DistributedTransactionIntegrationTestBase { // 继承分布式事务集成测试基类,复用通用测试逻辑

  @Override // 重写父类方法
  protected String getTestName() { // 获取测试名称,用于标识测试类型
    return "tx_cc"; // 返回测试名称标识符,tx_cc表示基于共识提交的事务测试
  }

  @Override // 重写父类方法
  protected final Properties getProperties(String testName) { // 获取测试配置属性,final表示子类不能重写
    Properties properties = new Properties(); // 创建新的Properties对象用于存储配置
    properties.putAll(getProps(testName)); // 将子类提供的配置属性复制到properties对象中

    // Add testName as a coordinator namespace suffix // 添加注释说明将测试名称作为协调器命名空间后缀
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties, testName); // 为协调器命名空间添加测试名称后缀,避免不同测试间的命名冲突

    return properties; // 返回配置好的Properties对象
  }

  protected abstract Properties getProps(String testName); // 抽象方法,由子类实现,返回特定存储后端的配置属性

  @Test // 标注为测试方法
  public void // 定义测试方法,测试在同一记录上执行两次Insert操作,当记录不存在时第二次Insert应抛出IllegalArgumentException
      insertAndInsert_forSameRecord_whenRecordNotExists_shouldThrowIllegalArgumentExceptionOnSecondInsert()
          throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act Assert // 执行操作并断言
    transaction.insert( // 执行第一次Insert操作,插入一条新记录
        Insert.newBuilder() // 使用构建器模式创建Insert操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Insert操作对象
    assertThatThrownBy( // 断言会抛出异常
            () -> // 执行lambda表达式
                transaction.insert( // 执行第二次Insert操作,尝试插入相同主键的记录
                    Insert.newBuilder() // 使用构建器模式创建Insert操作
                        .namespace(namespace) // 设置命名空间
                        .table(TABLE) // 设置表名
                        .partitionKey(partitionKey) // 设置分区键(与第一次相同)
                        .clusteringKey(clusteringKey) // 设置聚类键(与第一次相同)
                        .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
                        .build())) // 构建Insert操作对象
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException

    transaction.rollback(); // 回滚事务,清理测试数据
  }

  @Test // 标注为测试方法
  public void // 定义测试方法,测试在同一记录上执行两次Insert操作,当记录已存在时第二次Insert应抛出IllegalArgumentException
      insertAndInsert_forSameRecord_whenRecordExists_shouldThrowIllegalArgumentExceptionOnSecondInsert()
          throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    put(preparePut(0, 0)); // 先插入一条记录,模拟记录已存在的情况

    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act Assert // 执行操作并断言
    transaction.insert( // 执行第一次Insert操作,尝试插入已存在的记录
        Insert.newBuilder() // 使用构建器模式创建Insert操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Insert操作对象
    assertThatThrownBy( // 断言会抛出异常
            () -> // 执行lambda表达式
                transaction.insert( // 执行第二次Insert操作,尝试插入相同主键的记录
                    Insert.newBuilder() // 使用构建器模式创建Insert操作
                        .namespace(namespace) // 设置命名空间
                        .table(TABLE) // 设置表名
                        .partitionKey(partitionKey) // 设置分区键(与第一次相同)
                        .clusteringKey(clusteringKey) // 设置聚类键(与第一次相同)
                        .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
                        .build())) // 构建Insert操作对象
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException

    transaction.rollback(); // 回滚事务,清理测试数据
  }

  @Test // 标注为测试方法
  public void insertAndUpsert_forSameRecord_whenRecordNotExists_shouldWorkCorrectly() // 定义测试方法,测试Insert后Upsert同一记录,当记录不存在时应正常工作
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0
    int expectedBalance = 100; // 定义预期的余额值
    int expectedSomeColumn = 200; // 定义预期的其他列值

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act // 执行操作
    transaction.insert( // 执行Insert操作,插入一条新记录
        Insert.newBuilder() // 使用构建器模式创建Insert操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Insert操作对象
    transaction.upsert( // 执行Upsert操作,更新刚插入的记录
        Upsert.newBuilder() // 使用构建器模式创建Upsert操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键(与Insert相同)
            .clusteringKey(clusteringKey) // 设置聚类键(与Insert相同)
            .intValue(BALANCE, expectedBalance) // 更新余额字段的值
            .intValue(SOME_COLUMN, expectedSomeColumn) // 添加其他列的值
            .build()); // 构建Upsert操作对象

    transaction.commit(); // 提交事务,使变更持久化

    // Assert // 验证结果
    Optional<Result> optResult = get(prepareGet(0, 0)); // 获取记录,返回Optional包装的结果
    assertThat(optResult).isPresent(); // 断言记录存在
    Result result = optResult.get(); // 从Optional中获取Result对象
    assertThat(result.getInt(ACCOUNT_ID)).isEqualTo(0); // 断言账户ID为0
    assertThat(result.getInt(ACCOUNT_TYPE)).isEqualTo(0); // 断言账户类型为0
    assertThat(result.getInt(BALANCE)).isEqualTo(expectedBalance); // 断言余额为预期值100
    assertThat(result.getInt(SOME_COLUMN)).isEqualTo(expectedSomeColumn); // 断言其他列为预期值200
  }

  @Test // 标注为测试方法
  public void // 定义测试方法,测试Insert后Upsert同一记录,当记录已存在时提交应抛出CommitConflictException
      insertAndUpsert_forSameRecord_whenRecordExists_shouldThrowCommitConflictExceptionOnCommit()
          throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    put(preparePut(0, 0)); // 先插入一条记录,模拟记录已存在的情况

    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0
    int expectedBalance = 100; // 定义预期的余额值
    int expectedSomeColumn = 200; // 定义预期的其他列值

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act Assert // 执行操作并断言
    transaction.insert( // 执行Insert操作,尝试插入已存在的记录
        Insert.newBuilder() // 使用构建器模式创建Insert操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Insert操作对象
    transaction.upsert( // 执行Upsert操作,尝试更新记录
        Upsert.newBuilder() // 使用构建器模式创建Upsert操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键(与Insert相同)
            .clusteringKey(clusteringKey) // 设置聚类键(与Insert相同)
            .intValue(BALANCE, expectedBalance) // 更新余额字段的值
            .intValue(SOME_COLUMN, expectedSomeColumn) // 添加其他列的值
            .build()); // 构建Upsert操作对象

    assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 断言提交时抛出CommitConflictException,因为Insert与已存在记录冲突
  }

  @Test // 标注为测试方法
  public void insertAndUpdate_forSameRecord_whenRecordNotExists_shouldWorkCorrectly() // 定义测试方法,测试Insert后Update同一记录,当记录不存在时应正常工作
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0
    int expectedBalance = 100; // 定义预期的余额值
    int expectedSomeColumn = 200; // 定义预期的其他列值

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act // 执行操作
    transaction.insert( // 执行Insert操作,插入一条新记录
        Insert.newBuilder() // 使用构建器模式创建Insert操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Insert操作对象
    transaction.update( // 执行Update操作,更新刚插入的记录
        Update.newBuilder() // 使用构建器模式创建Update操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键(与Insert相同)
            .clusteringKey(clusteringKey) // 设置聚类键(与Insert相同)
            .intValue(BALANCE, expectedBalance) // 更新余额字段的值
            .intValue(SOME_COLUMN, expectedSomeColumn) // 添加其他列的值
            .build()); // 构建Update操作对象

    transaction.commit(); // 提交事务,使变更持久化

    // Assert // 验证结果
    Optional<Result> optResult = get(prepareGet(0, 0)); // 获取记录,返回Optional包装的结果
    assertThat(optResult).isPresent(); // 断言记录存在
    Result result = optResult.get(); // 从Optional中获取Result对象
    assertThat(result.getInt(ACCOUNT_ID)).isEqualTo(0); // 断言账户ID为0
    assertThat(result.getInt(ACCOUNT_TYPE)).isEqualTo(0); // 断言账户类型为0
    assertThat(result.getInt(BALANCE)).isEqualTo(expectedBalance); // 断言余额为预期值100
    assertThat(result.getInt(SOME_COLUMN)).isEqualTo(expectedSomeColumn); // 断言其他列为预期值200
  }

  @Test // 标注为测试方法
  public void // 定义测试方法,测试Insert后Update同一记录,当记录已存在时提交应抛出CommitConflictException
      insertAndUpdate_forSameRecord_whenRecordExists_shouldThrowCommitConflictExceptionOnCommit()
          throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    put(preparePut(0, 0)); // 先插入一条记录,模拟记录已存在的情况

    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0
    int expectedBalance = 100; // 定义预期的余额值
    int expectedSomeColumn = 200; // 定义预期的其他列值

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act Assert // 执行操作并断言
    transaction.insert( // 执行Insert操作,尝试插入已存在的记录
        Insert.newBuilder() // 使用构建器模式创建Insert操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Insert操作对象
    transaction.update( // 执行Update操作,尝试更新记录
        Update.newBuilder() // 使用构建器模式创建Update操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键(与Insert相同)
            .clusteringKey(clusteringKey) // 设置聚类键(与Insert相同)
            .intValue(BALANCE, expectedBalance) // 更新余额字段的值
            .intValue(SOME_COLUMN, expectedSomeColumn) // 添加其他列的值
            .build()); // 构建Update操作对象

    assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 断言提交时抛出CommitConflictException,因为Insert与已存在记录冲突
  }

  @Test // 标注为测试方法
  public void // 定义测试方法,测试Insert后Delete同一记录,当记录不存在时Delete应抛出IllegalArgumentException
      insertAndDelete_forSameRecord_whenRecordNotExists_shouldThrowIllegalArgumentExceptionOnDelete()
          throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act Assert // 执行操作并断言
    transaction.insert( // 执行Insert操作,插入一条新记录
        Insert.newBuilder() // 使用构建器模式创建Insert操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Insert操作对象
    assertThatThrownBy( // 断言会抛出异常
            () -> // 执行lambda表达式
                transaction.delete( // 执行Delete操作,尝试删除刚插入的记录
                    Delete.newBuilder() // 使用构建器模式创建Delete操作
                        .namespace(namespace) // 设置命名空间
                        .table(TABLE) // 设置表名
                        .partitionKey(partitionKey) // 设置分区键(与Insert相同)
                        .clusteringKey(clusteringKey) // 设置聚类键(与Insert相同)
                        .build())) // 构建Delete操作对象
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException,因为记录在事务中刚被插入,不能删除

    transaction.rollback(); // 回滚事务,清理测试数据
  }

  @Test // 标注为测试方法
  public void // 定义测试方法,测试Insert后Delete同一记录,当记录已存在时Delete应抛出IllegalArgumentException
      insertAndDelete_forSameRecord_whenRecordExists_shouldThrowIllegalArgumentExceptionOnDelete()
          throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    put(preparePut(0, 0)); // 先插入一条记录,模拟记录已存在的情况

    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act Assert // 执行操作并断言
    transaction.insert( // 执行Insert操作,尝试插入已存在的记录
        Insert.newBuilder() // 使用构建器模式创建Insert操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Insert操作对象
    assertThatThrownBy( // 断言会抛出异常
            () -> // 执行lambda表达式
                transaction.delete( // 执行Delete操作,尝试删除记录
                    Delete.newBuilder() // 使用构建器模式创建Delete操作
                        .namespace(namespace) // 设置命名空间
                        .table(TABLE) // 设置表名
                        .partitionKey(partitionKey) // 设置分区键(与Insert相同)
                        .clusteringKey(clusteringKey) // 设置聚类键(与Insert相同)
                        .build())) // 构建Delete操作对象
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException,因为Insert操作与Delete操作冲突

    transaction.rollback(); // 回滚事务,清理测试数据
  }

  @Test // 标注为测试方法
  public void upsertAndInsert_forSameRecord_shouldThrowIllegalArgumentExceptionOnInsert() // 定义测试方法,测试Upsert后Insert同一记录,Insert应抛出IllegalArgumentException
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act Assert // 执行操作并断言
    transaction.upsert( // 执行Upsert操作,插入或更新记录
        Upsert.newBuilder() // 使用构建器模式创建Upsert操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Upsert操作对象
    assertThatThrownBy( // 断言会抛出异常
            () -> // 执行lambda表达式
                transaction.insert( // 执行Insert操作,尝试插入相同主键的记录
                    Insert.newBuilder() // 使用构建器模式创建Insert操作
                        .namespace(namespace) // 设置命名空间
                        .table(TABLE) // 设置表名
                        .partitionKey(partitionKey) // 设置分区键(与Upsert相同)
                        .clusteringKey(clusteringKey) // 设置聚类键(与Upsert相同)
                        .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
                        .build())) // 构建Insert操作对象
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException,因为Upsert已标记该记录

    transaction.rollback(); // 回滚事务,清理测试数据
  }

  @Test // 标注为测试方法
  public void upsertAndUpsert_forSameRecord_shouldWorkCorrectly() // 定义测试方法,测试两次Upsert同一记录,应正常工作,第二次Upsert会覆盖第一次
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0
    int expectedBalance = 100; // 定义预期的余额值
    int expectedSomeColumn = 200; // 定义预期的其他列值

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act // 执行操作
    transaction.upsert( // 执行第一次Upsert操作
        Upsert.newBuilder() // 使用构建器模式创建Upsert操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Upsert操作对象
    transaction.upsert( // 执行第二次Upsert操作,覆盖第一次的值
        Upsert.newBuilder() // 使用构建器模式创建Upsert操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键(与第一次相同)
            .clusteringKey(clusteringKey) // 设置聚类键(与第一次相同)
            .intValue(BALANCE, expectedBalance) // 更新余额字段的值为预期值
            .intValue(SOME_COLUMN, expectedSomeColumn) // 添加其他列的值
            .build()); // 构建Upsert操作对象

    transaction.commit(); // 提交事务,使变更持久化

    // Assert // 验证结果
    Optional<Result> optResult = get(prepareGet(0, 0)); // 获取记录,返回Optional包装的结果
    assertThat(optResult).isPresent(); // 断言记录存在
    Result result = optResult.get(); // 从Optional中获取Result对象
    assertThat(result.getInt(ACCOUNT_ID)).isEqualTo(0); // 断言账户ID为0
    assertThat(result.getInt(ACCOUNT_TYPE)).isEqualTo(0); // 断言账户类型为0
    assertThat(result.getInt(BALANCE)).isEqualTo(expectedBalance); // 断言余额为第二次Upsert的预期值100
    assertThat(result.getInt(SOME_COLUMN)).isEqualTo(expectedSomeColumn); // 断言其他列为第二次Upsert的预期值200
  }

  @Test // 标注为测试方法
  public void upsertAndUpdate_forSameRecord_shouldWorkCorrectly() // 定义测试方法,测试Upsert后Update同一记录,应正常工作
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0
    int expectedBalance = 100; // 定义预期的余额值
    int expectedSomeColumn = 200; // 定义预期的其他列值

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act // 执行操作
    transaction.upsert( // 执行Upsert操作,插入或更新记录
        Upsert.newBuilder() // 使用构建器模式创建Upsert操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Upsert操作对象
    transaction.update( // 执行Update操作,更新记录
        Update.newBuilder() // 使用构建器模式创建Update操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键(与Upsert相同)
            .clusteringKey(clusteringKey) // 设置聚类键(与Upsert相同)
            .intValue(BALANCE, expectedBalance) // 更新余额字段的值为预期值
            .intValue(SOME_COLUMN, expectedSomeColumn) // 添加其他列的值
            .build()); // 构建Update操作对象

    transaction.commit(); // 提交事务,使变更持久化

    // Assert // 验证结果
    Optional<Result> optResult = get(prepareGet(0, 0)); // 获取记录,返回Optional包装的结果
    assertThat(optResult).isPresent(); // 断言记录存在
    Result result = optResult.get(); // 从Optional中获取Result对象
    assertThat(result.getInt(ACCOUNT_ID)).isEqualTo(0); // 断言账户ID为0
    assertThat(result.getInt(ACCOUNT_TYPE)).isEqualTo(0); // 断言账户类型为0
    assertThat(result.getInt(BALANCE)).isEqualTo(expectedBalance); // 断言余额为Update的预期值100
    assertThat(result.getInt(SOME_COLUMN)).isEqualTo(expectedSomeColumn); // 断言其他列为Update的预期值200
  }

  @Test // 标注为测试方法
  public void upsertAndDelete_forSameRecord_shouldWorkCorrectly() // 定义测试方法,测试Upsert后Delete同一记录,应正常工作,记录应被删除
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act // 执行操作
    transaction.upsert( // 执行Upsert操作,插入或更新记录
        Upsert.newBuilder() // 使用构建器模式创建Upsert操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Upsert操作对象
    transaction.delete( // 执行Delete操作,删除记录
        Delete.newBuilder() // 使用构建器模式创建Delete操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键(与Upsert相同)
            .clusteringKey(clusteringKey) // 设置聚类键(与Upsert相同)
            .build()); // 构建Delete操作对象

    transaction.commit(); // 提交事务,使变更持久化

    // Assert // 验证结果
    Optional<Result> optResult = get(prepareGet(0, 0)); // 获取记录,返回Optional包装的结果
    assertThat(optResult).isNotPresent(); // 断言记录不存在,因为已被删除
  }

  @Test // 标注为测试方法
  public void updateAndInsert_forSameRecord_whenRecordNotExists_shouldWorkCorrectly() // 定义测试方法,测试Update后Insert同一记录,当记录不存在时应正常工作
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0
    int expectedBalance = 100; // 定义预期的余额值
    int expectedSomeColumn = 200; // 定义预期的其他列值

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act // 执行操作
    transaction.update( // 执行Update操作,尝试更新不存在的记录
        Update.newBuilder() // 使用构建器模式创建Update操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Update操作对象
    transaction.insert( // 执行Insert操作,插入记录
        Insert.newBuilder() // 使用构建器模式创建Insert操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键(与Update相同)
            .clusteringKey(clusteringKey) // 设置聚类键(与Update相同)
            .intValue(BALANCE, expectedBalance) // 设置余额字段的预期值
            .intValue(SOME_COLUMN, expectedSomeColumn) // 添加其他列的值
            .build()); // 构建Insert操作对象

    transaction.commit(); // 提交事务,使变更持久化

    // Assert // 验证结果
    Optional<Result> optResult = get(prepareGet(0, 0)); // 获取记录,返回Optional包装的结果
    assertThat(optResult).isPresent(); // 断言记录存在
    Result result = optResult.get(); // 从Optional中获取Result对象
    assertThat(result.getInt(ACCOUNT_ID)).isEqualTo(0); // 断言账户ID为0
    assertThat(result.getInt(ACCOUNT_TYPE)).isEqualTo(0); // 断言账户类型为0
    assertThat(result.getInt(BALANCE)).isEqualTo(expectedBalance); // 断言余额为Insert的预期值100
    assertThat(result.getInt(SOME_COLUMN)).isEqualTo(expectedSomeColumn); // 断言其他列为Insert的预期值200
  }

  @Test // 标注为测试方法
  public void // 定义测试方法,测试Update后Insert同一记录,当记录已存在时Insert应抛出IllegalArgumentException
      updateAndInsert_forSameRecord_whenRecordExists_shouldThrowIllegalArgumentExceptionOnInsert()
          throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    put(preparePut(0, 0)); // 先插入一条记录,模拟记录已存在的情况

    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0
    int expectedBalance = 100; // 定义预期的余额值
    int expectedSomeColumn = 200; // 定义预期的其他列值

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act Assert // 执行操作并断言
    transaction.update( // 执行Update操作,更新记录
        Update.newBuilder() // 使用构建器模式创建Update操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Update操作对象
    assertThatThrownBy( // 断言会抛出异常
            () -> // 执行lambda表达式
                transaction.insert( // 执行Insert操作,尝试插入已存在主键的记录
                    Insert.newBuilder() // 使用构建器模式创建Insert操作
                        .namespace(namespace) // 设置命名空间
                        .table(TABLE) // 设置表名
                        .partitionKey(partitionKey) // 设置分区键(与Update相同)
                        .clusteringKey(clusteringKey) // 设置聚类键(与Update相同)
                        .intValue(BALANCE, expectedBalance) // 设置余额字段的预期值
                        .intValue(SOME_COLUMN, expectedSomeColumn) // 添加其他列的值
                        .build())) // 构建Insert操作对象
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException,因为Update已标记该记录

    transaction.rollback(); // 回滚事务,清理测试数据
  }

  @Test // 标注为测试方法
  public void updateAndUpsert_forSameRecord_whenRecordNotExists_shouldWorkCorrectly() // 定义测试方法,测试Update后Upsert同一记录,当记录不存在时应正常工作
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0
    int expectedBalance = 100; // 定义预期的余额值
    int expectedSomeColumn = 200; // 定义预期的其他列值

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act // 执行操作
    transaction.update( // 执行Update操作,尝试更新不存在的记录
        Update.newBuilder() // 使用构建器模式创建Update操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Update操作对象
    transaction.upsert( // 执行Upsert操作,插入记录
        Upsert.newBuilder() // 使用构建器模式创建Upsert操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键(与Update相同)
            .clusteringKey(clusteringKey) // 设置聚类键(与Update相同)
            .intValue(BALANCE, expectedBalance) // 设置余额字段的预期值
            .intValue(SOME_COLUMN, expectedSomeColumn) // 添加其他列的值
            .build()); // 构建Upsert操作对象

    transaction.commit(); // 提交事务,使变更持久化

    // Assert // 验证结果
    Optional<Result> optResult = get(prepareGet(0, 0)); // 获取记录,返回Optional包装的结果
    assertThat(optResult).isPresent(); // 断言记录存在
    Result result = optResult.get(); // 从Optional中获取Result对象
    assertThat(result.getInt(ACCOUNT_ID)).isEqualTo(0); // 断言账户ID为0
    assertThat(result.getInt(ACCOUNT_TYPE)).isEqualTo(0); // 断言账户类型为0
    assertThat(result.getInt(BALANCE)).isEqualTo(expectedBalance); // 断言余额为Upsert的预期值100
    assertThat(result.getInt(SOME_COLUMN)).isEqualTo(expectedSomeColumn); // 断言其他列为Upsert的预期值200
  }

  @Test // 标注为测试方法
  public void updateAndUpsert_forSameRecord_whenRecordExists_shouldWorkCorrectly() // 定义测试方法,测试Update后Upsert同一记录,当记录已存在时应正常工作
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    put(preparePut(0, 0)); // 先插入一条记录,模拟记录已存在的情况

    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0
    int expectedBalance = 100; // 定义预期的余额值
    int expectedSomeColumn = 200; // 定义预期的其他列值

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act // 执行操作
    transaction.update( // 执行Update操作,更新记录
        Update.newBuilder() // 使用构建器模式创建Update操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Update操作对象
    transaction.upsert( // 执行Upsert操作,更新记录
        Upsert.newBuilder() // 使用构建器模式创建Upsert操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键(与Update相同)
            .clusteringKey(clusteringKey) // 设置聚类键(与Update相同)
            .intValue(BALANCE, expectedBalance) // 设置余额字段的预期值
            .intValue(SOME_COLUMN, expectedSomeColumn) // 添加其他列的值
            .build()); // 构建Upsert操作对象

    transaction.commit(); // 提交事务,使变更持久化

    // Assert // 验证结果
    Optional<Result> optResult = get(prepareGet(0, 0)); // 获取记录,返回Optional包装的结果
    assertThat(optResult).isPresent(); // 断言记录存在
    Result result = optResult.get(); // 从Optional中获取Result对象
    assertThat(result.getInt(ACCOUNT_ID)).isEqualTo(0); // 断言账户ID为0
    assertThat(result.getInt(ACCOUNT_TYPE)).isEqualTo(0); // 断言账户类型为0
    assertThat(result.getInt(BALANCE)).isEqualTo(expectedBalance); // 断言余额为Upsert的预期值100
    assertThat(result.getInt(SOME_COLUMN)).isEqualTo(expectedSomeColumn); // 断言其他列为Upsert的预期值200
  }

  @Test // 标注为测试方法
  public void updateAndUpdate_forSameRecord_whenRecordNotExists_shouldWorkCorrectly() // 定义测试方法,测试两次Update同一记录,当记录不存在时应正常工作,记录最终不存在
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act // 执行操作
    transaction.update( // 执行第一次Update操作,尝试更新不存在的记录
        Update.newBuilder() // 使用构建器模式创建Update操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Update操作对象
    transaction.update( // 执行第二次Update操作,尝试更新不存在的记录
        Update.newBuilder() // 使用构建器模式创建Update操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键(与第一次相同)
            .clusteringKey(clusteringKey) // 设置聚类键(与第一次相同)
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Update操作对象

    transaction.commit(); // 提交事务,使变更持久化

    // Assert // 验证结果
    Optional<Result> optResult = get(prepareGet(0, 0)); // 获取记录,返回Optional包装的结果
    assertThat(optResult).isNotPresent(); // 断言记录不存在,因为Update操作对不存在的记录不会创建新记录
  }

  @Test // 标注为测试方法
  public void updateAndUpdate_forSameRecord_whenRecordExists_shouldWorkCorrectly() // 定义测试方法,测试两次Update同一记录,当记录已存在时应正常工作,第二次Update会覆盖第一次
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    put(preparePut(0, 0)); // 先插入一条记录,模拟记录已存在的情况

    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0
    int expectedBalance = 100; // 定义预期的余额值
    int expectedSomeColumn = 200; // 定义预期的其他列值

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act // 执行操作
    transaction.update( // 执行第一次Update操作
        Update.newBuilder() // 使用构建器模式创建Update操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Update操作对象
    transaction.update( // 执行第二次Update操作,覆盖第一次的值
        Update.newBuilder() // 使用构建器模式创建Update操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键(与第一次相同)
            .clusteringKey(clusteringKey) // 设置聚类键(与第一次相同)
            .intValue(BALANCE, expectedBalance) // 更新余额字段的值为预期值
            .intValue(SOME_COLUMN, expectedSomeColumn) // 添加其他列的值
            .build()); // 构建Update操作对象

    transaction.commit(); // 提交事务,使变更持久化

    // Assert // 验证结果
    Optional<Result> optResult = get(prepareGet(0, 0)); // 获取记录,返回Optional包装的结果
    assertThat(optResult).isPresent(); // 断言记录存在
    Result result = optResult.get(); // 从Optional中获取Result对象
    assertThat(result.getInt(ACCOUNT_ID)).isEqualTo(0); // 断言账户ID为0
    assertThat(result.getInt(ACCOUNT_TYPE)).isEqualTo(0); // 断言账户类型为0
    assertThat(result.getInt(BALANCE)).isEqualTo(expectedBalance); // 断言余额为第二次Update的预期值100
    assertThat(result.getInt(SOME_COLUMN)).isEqualTo(expectedSomeColumn); // 断言其他列为第二次Update的预期值200
  }

  @Test // 标注为测试方法
  public void updateAndDelete_forSameRecord_whenRecordNotExists_shouldWorkCorrectly() // 定义测试方法,测试Update后Delete同一记录,当记录不存在时应正常工作,记录最终不存在
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act // 执行操作
    transaction.update( // 执行Update操作,尝试更新不存在的记录
        Update.newBuilder() // 使用构建器模式创建Update操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Update操作对象
    transaction.delete( // 执行Delete操作,尝试删除不存在的记录
        Delete.newBuilder() // 使用构建器模式创建Delete操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键(与Update相同)
            .clusteringKey(clusteringKey) // 设置聚类键(与Update相同)
            .build()); // 构建Delete操作对象

    transaction.commit(); // 提交事务,使变更持久化

    // Assert // 验证结果
    Optional<Result> optResult = get(prepareGet(0, 0)); // 获取记录,返回Optional包装的结果
    assertThat(optResult).isNotPresent(); // 断言记录不存在,因为Update和Delete操作对不存在的记录都不会创建新记录
  }

  @Test // 标注为测试方法
  public void updateAndDelete_forSameRecord_whenRecordExists_shouldWorkCorrectly() // 定义测试方法,测试Update后Delete同一记录,当记录已存在时应正常工作,记录应被删除
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    put(preparePut(0, 0)); // 先插入一条记录,模拟记录已存在的情况

    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act // 执行操作
    transaction.update( // 执行Update操作,更新记录
        Update.newBuilder() // 使用构建器模式创建Update操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Update操作对象
    transaction.delete( // 执行Delete操作,删除记录
        Delete.newBuilder() // 使用构建器模式创建Delete操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键(与Update相同)
            .clusteringKey(clusteringKey) // 设置聚类键(与Update相同)
            .build()); // 构建Delete操作对象

    transaction.commit(); // 提交事务,使变更持久化

    // Assert // 验证结果
    Optional<Result> optResult = get(prepareGet(0, 0)); // 获取记录,返回Optional包装的结果
    assertThat(optResult).isNotPresent(); // 断言记录不存在,因为已被删除
  }

  @Test // 标注为测试方法
  public void // 定义测试方法,测试Delete后Insert同一记录,当记录已存在时Insert应抛出IllegalArgumentException
      deleteAndInsert_forSameRecord_whenRecordExists_shouldThrowIllegalArgumentExceptionOnInsert()
          throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    put(preparePut(0, 0)); // 先插入一条记录,模拟记录已存在的情况

    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act Assert // 执行操作并断言
    transaction.delete( // 执行Delete操作,删除记录
        Delete.newBuilder() // 使用构建器模式创建Delete操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build()); // 构建Delete操作对象
    assertThatThrownBy( // 断言会抛出异常
            () -> // 执行lambda表达式
                transaction.insert( // 执行Insert操作,尝试插入记录
                    Insert.newBuilder() // 使用构建器模式创建Insert操作
                        .namespace(namespace) // 设置命名空间
                        .table(TABLE) // 设置表名
                        .partitionKey(partitionKey) // 设置分区键(与Delete相同)
                        .clusteringKey(clusteringKey) // 设置聚类键(与Delete相同)
                        .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
                        .build())) // 构建Insert操作对象
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException,因为Delete已标记该记录为删除

    transaction.rollback(); // 回滚事务,清理测试数据
  }

  @Test // 标注为测试方法
  public void // 定义测试方法,测试Delete后Upsert同一记录,当记录已存在时Upsert应抛出IllegalArgumentException
      deleteAndUpsert_forSameRecord_whenRecordExists_shouldThrowIllegalArgumentExceptionOnUpsert()
          throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    put(preparePut(0, 0)); // 先插入一条记录,模拟记录已存在的情况

    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act Assert // 执行操作并断言
    transaction.delete( // 执行Delete操作,删除记录
        Delete.newBuilder() // 使用构建器模式创建Delete操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build()); // 构建Delete操作对象
    assertThatThrownBy( // 断言会抛出异常
            () -> // 执行lambda表达式
                transaction.upsert( // 执行Upsert操作,尝试插入或更新记录
                    Upsert.newBuilder() // 使用构建器模式创建Upsert操作
                        .namespace(namespace) // 设置命名空间
                        .table(TABLE) // 设置表名
                        .partitionKey(partitionKey) // 设置分区键(与Delete相同)
                        .clusteringKey(clusteringKey) // 设置聚类键(与Delete相同)
                        .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
                        .build())) // 构建Upsert操作对象
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException,因为Delete已标记该记录为删除

    transaction.rollback(); // 回滚事务,清理测试数据
  }

  @Test // 标注为测试方法
  public void deleteAndUpdate_forSameRecord_whenRecordExists_shouldDoNothing() // 定义测试方法,测试Delete后Update同一记录,当记录已存在时应不做任何操作,记录最终被删除
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    put(preparePut(0, 0)); // 先插入一条记录,模拟记录已存在的情况

    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act // 执行操作
    transaction.delete( // 执行Delete操作,删除记录
        Delete.newBuilder() // 使用构建器模式创建Delete操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build()); // 构建Delete操作对象
    transaction.update( // 执行Update操作,尝试更新已删除的记录
        Update.newBuilder() // 使用构建器模式创建Update操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键(与Delete相同)
            .clusteringKey(clusteringKey) // 设置聚类键(与Delete相同)
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额字段的初始值
            .build()); // 构建Update操作对象

    transaction.commit(); // 提交事务,使变更持久化

    // Assert // 验证结果
    Optional<Result> optResult = get(prepareGet(0, 0)); // 获取记录,返回Optional包装的结果
    assertThat(optResult).isNotPresent(); // 断言记录不存在,因为已被Delete操作删除,Update操作对已删除的记录不生效
  }

  @Test // 标注为测试方法
  public void deleteAndDelete_forSameRecord_shouldWorkCorrectly() // 定义测试方法,测试两次Delete同一记录,应正常工作,记录最终被删除
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备测试数据
    put(preparePut(0, 0)); // 先插入一条记录,模拟记录已存在的情况

    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 创建分区键,账户ID为0
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 创建聚类键,账户类型为0

    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务

    // Act // 执行操作
    transaction.delete( // 执行第一次Delete操作,删除记录
        Delete.newBuilder() // 使用构建器模式创建Delete操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build()); // 构建Delete操作对象
    transaction.delete( // 执行第二次Delete操作,再次删除记录
        Delete.newBuilder() // 使用构建器模式创建Delete操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键(与第一次相同)
            .clusteringKey(clusteringKey) // 设置聚类键(与第一次相同)
            .build()); // 构建Delete操作对象

    transaction.commit(); // 提交事务,使变更持久化

    // Assert // 验证结果
    Optional<Result> optResult = get(prepareGet(0, 0)); // 获取记录,返回Optional包装的结果
    assertThat(optResult).isNotPresent(); // 断言记录不存在,因为已被删除
  }
}