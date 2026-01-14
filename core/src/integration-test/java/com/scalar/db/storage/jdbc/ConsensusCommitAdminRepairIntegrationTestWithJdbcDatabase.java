package com.scalar.db.storage.jdbc; // 定义包路径，表明该类位于JDBC存储模块中，专门用于JDBC数据库的集成测试

import com.google.common.util.concurrent.Uninterruptibles; // 引入Google Guava库的不可中断工具类，用于线程睡眠操作，确保不会被中断

import com.google.errorprone.annotations.concurrent.LazyInit; // 引入Error Prone库的懒加载注解，用于标记延迟初始化的字段，优化性能

import com.scalar.db.config.DatabaseConfig; // 引入ScalarDB的数据库配置类，用于封装数据库连接和配置信息

import com.scalar.db.transaction.consensuscommit.ConsensusCommitAdminRepairIntegrationTestBase; // 引入Consensus Commit协议的管理员修复集成测试基类，提供测试框架和通用测试方法

import java.util.Properties; // 引入Java标准库的Properties类，用于存储键值对形式的配置属性

import java.util.concurrent.TimeUnit; // 引入Java并发库的时间单位枚举类，用于指定时间单位（如毫秒、秒等）

public class ConsensusCommitAdminRepairIntegrationTestWithJdbcDatabase // 定义JDBC数据库的Consensus Commit管理员修复集成测试类，继承自基类，专门测试JDBC存储的后台修复功能
    extends ConsensusCommitAdminRepairIntegrationTestBase { // 继承Consensus Commit管理员修复集成测试基类，复用基类的测试逻辑和方法
  @LazyInit private RdbEngineStrategy rdbEngine; // 声明懒加载的RDB引擎策略对象，用于识别和适配不同的关系型数据库（如MySQL、PostgreSQL等），延迟初始化以提升启动性能

  @Override // 标注重写父类方法，表明该方法实现了基类中定义的抽象方法
  protected Properties getProps(String testName) { // 重写获取测试配置属性的方法，参数testName用于标识当前测试名称，返回包含JDBC连接配置的Properties对象
    return JdbcEnv.getProperties(testName); // 调用JdbcEnv工具类获取当前测试所需的JDBC配置属性，包括数据库URL、用户名、密码等信息
  }

  @Override // 标注重写父类方法，表明该方法实现了基类中定义的初始化逻辑
  protected void initialize(String testName) throws Exception { // 重写初始化方法，在测试开始前设置测试环境，参数testName标识当前测试，可能抛出异常
    super.initialize(testName); // 调用父类的初始化方法，执行通用的测试环境设置，如创建分布式存储和事务管理器实例
    Properties properties = getProperties(testName); // 获取当前测试的配置属性，用于后续创建JDBC相关工具类和引擎策略对象
    adminTestUtils = new JdbcAdminTestUtils(properties); // 创建JDBC管理员测试工具类实例，用于执行数据库管理操作（如创建表、删除表等）
    rdbEngine = RdbEngineFactory.create(new JdbcConfig(new DatabaseConfig(properties))); // 通过RDB引擎工厂创建关系型数据库策略对象，根据配置自动识别数据库类型（MySQL、PostgreSQL等），用于后续针对特定数据库的处理逻辑
  }

  @Override // 标注重写父类方法，表明该方法实现了基类中定义的等待DDL操作完成的逻辑
  protected void waitForDifferentSessionDdl() { // 重写等待不同会话DDL操作完成的方法，用于处理跨会话的数据定义语言（DDL）同步问题
    if (JdbcTestUtils.isYugabyte(rdbEngine)) { // 判断当前数据库引擎是否为YugabyteDB，YugabyteDB是分布式SQL数据库，需要特殊处理
      // This is needed to avoid schema or catalog version mismatch database errors. // 原有注释说明：这是为了避免schema或catalog版本不匹配导致的数据库错误
      Uninterruptibles.sleepUninterruptibly(1000, TimeUnit.MILLISECONDS); // 如果是YugabyteDB，则不可中断地睡眠1000毫秒，等待数据库schema版本同步完成，避免并发DDL操作导致的版本冲突
      return; // 直接返回，跳过父类的等待逻辑，因为YugabyteDB需要特殊的等待时间
    }
    super.waitForDifferentSessionDdl(); // 如果不是YugabyteDB，则调用父类的默认等待逻辑，执行标准的不同会话DDL操作等待处理
  }
} // 类定义结束，该类提供了针对JDBC数据库的Consensus Commit管理员修复功能的集成测试实现，特别是针对YugabyteDB的特殊处理逻辑
