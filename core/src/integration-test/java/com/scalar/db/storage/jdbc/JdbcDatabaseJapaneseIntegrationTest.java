package com.scalar.db.storage.jdbc; // JDBC存储实现的包路径

import com.scalar.db.api.DistributedStorageJapaneseIntegrationTestBase; // 导入分布式存储日语集成测试基类
import java.util.Properties; // 导入Java属性类，用于配置信息

public class JdbcDatabaseJapaneseIntegrationTest // JDBC数据库日语集成测试类，用于测试JDBC存储实现对日语字符的支持能力，继承自分布式存储日语集成测试基类，通过复用基类的测试逻辑来验证JDBC存储在处理日语字符时的正确性
    extends DistributedStorageJapaneseIntegrationTestBase { // 继承分布式存储日语集成测试基类，获得通用的日语字符测试用例

  @Override // 重写父类方法，提供JDBC特定的属性配置
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，参数testName为测试名称，返回包含JDBC连接等配置信息的Properties对象
    return JdbcEnv.getProperties(testName); // 调用JdbcEnv工具类获取指定测试名称对应的属性配置，包括数据库连接URL、用户名、密码等必要参数
  } // 方法结束
} // 类定义结束
