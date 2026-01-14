package com.scalar.db.storage.jdbc;

import com.google.common.util.concurrent.Uninterruptibles;
import com.google.errorprone.annotations.concurrent.LazyInit;
import com.scalar.db.api.DistributedStorageAdminRepairIntegrationTestBase;
import com.scalar.db.config.DatabaseConfig;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

public class JdbcAdminRepairIntegrationTest // JDBC存储管理器的修复集成测试类，继承自分布式存储管理器修复集成测试基类，用于测试JDBC存储的修复功能
    extends DistributedStorageAdminRepairIntegrationTestBase { // 继承基类以复用通用的修复测试逻辑
  @LazyInit private RdbEngineStrategy rdbEngine; // 延迟初始化的关系数据库引擎策略对象，用于识别和适配不同的数据库类型（如MySQL、PostgreSQL、Yugabyte等）

  @Override // 重写父类方法，获取测试配置属性
  protected Properties getProperties(String testName) { // 根据测试名称返回对应的数据库配置属性
    return JdbcEnv.getProperties(testName); // 从JdbcEnv环境类中获取指定测试名称的配置属性
  } // 方法结束

  @Override // 重写父类方法，初始化测试环境
  protected void initialize(String testName) throws Exception { // 初始化测试环境，包括创建管理器工具和数据库引擎
    super.initialize(testName); // 调用父类的初始化方法，完成基础初始化工作
    Properties properties = getProperties(testName); // 获取当前测试的配置属性
    adminTestUtils = new JdbcAdminTestUtils(properties); // 创建JDBC管理器测试工具实例，用于辅助测试操作
    rdbEngine = RdbEngineFactory.create(new JdbcConfig(new DatabaseConfig(properties))); // 根据配置创建关系数据库引擎策略对象，用于后续数据库类型判断
  } // 方法结束

  @Override // 重写父类方法，等待不同会话的DDL操作完成
  protected void waitForDifferentSessionDdl() { // 等待不同会话的DDL（数据定义语言）操作完成，某些数据库需要此机制来避免并发DDL冲突
    if (JdbcTestUtils.isYugabyte(rdbEngine)) { // 判断当前数据库引擎是否为Yugabyte
      // This is needed to avoid schema or catalog version mismatch database errors. // 这是必要的，用于避免schema或catalog版本不匹配导致的数据库错误
      Uninterruptibles.sleepUninterruptibly(1000, TimeUnit.MILLISECONDS); // 对于Yugabyte数据库，无条件休眠1秒以确保DDL操作在不同会话间生效
      return; // 直接返回，不调用父类的等待逻辑
    } // if语句结束
    super.waitForDifferentSessionDdl(); // 对于非Yugabyte数据库，调用父类的标准等待逻辑
  } // 方法结束
} // 类定义结束
