package com.scalar.db.transaction.consensuscommit; // 基于共识提交协议的事务管理器集成测试基类，用于测试分布式事务管理相关的管理功能

import com.google.common.util.concurrent.Uninterruptibles; // 导入Guava的不可中断工具类，用于线程休眠等操作
import com.scalar.db.api.DistributedTransaction; // 导入分布式事务接口
import com.scalar.db.api.DistributedTransactionAdminIntegrationTestBase; // 导入分布式事务管理器集成测试基类
import com.scalar.db.api.DistributedTransactionManager; // 导入分布式事务管理器接口
import com.scalar.db.api.Insert; // 导入插入操作接口
import com.scalar.db.api.Result; // 导入查询结果接口
import com.scalar.db.api.Scan; // 导入扫描操作接口
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常类
import java.util.List; // 导入List集合接口
import java.util.Properties; // 导入Properties配置类
import java.util.concurrent.TimeUnit; // 导入时间单位枚举

public abstract class ConsensusCommitAdminIntegrationTestBase // 基于共识提交协议的事务管理器集成测试基类，继承自分布式事务管理器集成测试基类，提供测试协调器命名空间后缀等功能
    extends DistributedTransactionAdminIntegrationTestBase { // 继承分布式事务管理器集成测试基类

  @Override // 重写父类方法
  protected String getTestName() { // 获取测试名称方法，返回共识提交事务管理器测试的标识符
    return "tx_admin_cc"; // 返回测试名称字符串，标识为共识提交事务管理器管理测试
  } // 方法结束

  @Override // 重写父类方法
  protected final Properties getProperties(String testName) { // 获取测试配置属性方法，添加协调器命名空间后缀
    Properties properties = new Properties(); // 创建新的Properties对象用于存储配置
    properties.putAll(getProps(testName)); // 将子类提供的配置属性全部复制到新的Properties对象中

    // Add testName as a coordinator namespace suffix // 将测试名称作为协调器命名空间的后缀，避免不同测试之间的命名冲突
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties, testName); // 调用测试工具类方法，为协调器命名空间添加测试名称后缀

    return properties; // 返回配置好的Properties对象
  } // 方法结束

  protected abstract Properties getProps(String testName); // 抽象方法，由子类实现，返回基础配置属性，测试名称作为参数

  @Override // 重写父类方法
  protected void transactionalInsert(Insert insert) throws TransactionException { // 在事务中执行插入操作的方法，使用分布式事务保证原子性
    // Wait for cache expiry // 等待缓存过期，确保读取到最新的元数据
    Uninterruptibles.sleepUninterruptibly(1, TimeUnit.SECONDS); // 不可中断地休眠1秒，等待缓存过期

    try (DistributedTransactionManager manager = transactionFactory.getTransactionManager()) { // 使用try-with-resources创建事务管理器，确保资源正确关闭
      DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务
      transaction.insert(insert); // 在事务中执行插入操作
      transaction.commit(); // 提交事务，使插入操作持久化
    } // 自动关闭事务管理器资源
  } // 方法结束

  @Override // 重写父类方法
  protected List<Result> transactionalScan(Scan scan) throws TransactionException { // 在事务中执行扫描操作的方法，返回扫描结果列表
    // Wait for cache expiry // 等待缓存过期，确保读取到最新的元数据
    Uninterruptibles.sleepUninterruptibly(1, TimeUnit.SECONDS); // 不可中断地休眠1秒，等待缓存过期

    try (DistributedTransactionManager manager = transactionFactory.getTransactionManager()) { // 使用try-with-resources创建事务管理器，确保资源正确关闭
      DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务
      List<Result> results = transaction.scan(scan); // 在事务中执行扫描操作，获取结果列表
      transaction.commit(); // 提交事务
      return results; // 返回扫描结果列表
    } // 自动关闭事务管理器资源
  } // 方法结束
} // 类结束
