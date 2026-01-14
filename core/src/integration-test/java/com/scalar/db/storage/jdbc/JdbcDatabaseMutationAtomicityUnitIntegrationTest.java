package com.scalar.db.storage.jdbc; // JDBC数据库存储包，包含基于JDBC的数据库实现相关类

import com.scalar.db.api.DistributedStorageMutationAtomicityUnitIntegrationTestBase; // 导入分布式存储原子性单元集成测试基类，用于测试分布式存储的原子性单元功能
import java.util.Properties; // 导入Java属性类，用于存储配置属性

public class JdbcDatabaseMutationAtomicityUnitIntegrationTest // JDBC数据库原子性单元集成测试类，用于测试JDBC数据库实现的原子性单元功能，继承自分布式存储原子性单元集成测试基类
    extends DistributedStorageMutationAtomicityUnitIntegrationTestBase { // 继承分布式存储原子性单元集成测试基类，复用测试框架和测试方法

  @Override // 重写父类方法注解，表示该方法覆盖了父类的getProperties方法
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，根据测试名称返回对应的JDBC数据库配置属性，testName参数用于标识不同的测试用例
    return JdbcEnv.getProperties(testName); // 调用JdbcEnv工具类的getProperties静态方法，根据测试名称获取JDBC数据库的连接配置属性并返回
  } // 方法结束
} // 类定义结束
