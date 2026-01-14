package com.scalar.db.storage.cassandra; // 定义包名，该类位于com.scalar.db.storage.cassandra包下

import com.scalar.db.api.DistributedStorageJapaneseIntegrationTestBase; // 导入分布式存储日语集成测试基类，提供日语字符处理的测试基础功能
import java.util.Collections; // 导入Java集合工具类，用于创建不可修改的集合
import java.util.Map; // 导入Map接口，用于存储键值对映射关系
import java.util.Properties; // 导入Properties类，用于管理配置属性

public class CassandraJapaneseIntegrationTest // Cassandra日语集成测试类，用于验证Cassandra存储对日语字符的支持和兼容性
    extends DistributedStorageJapaneseIntegrationTestBase { // 继承分布式存储日语集成测试基类，复用通用的日语字符测试逻辑
  @Override // 重写父类方法注解，表示该方法覆盖了父类的实现
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，根据测试名称返回Cassandra环境的配置属性
    return CassandraEnv.getProperties(testName); // 调用CassandraEnv工具类的getProperties方法，获取指定测试名称对应的Cassandra配置属性
  } // 方法结束

  @Override // 重写父类方法注解，表示该方法覆盖了父类的实现
  protected Map<String, String> getCreationOptions() { // 获取创建选项方法，返回Cassandra表创建时的配置选项
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 创建并返回一个只包含复制因子的单元素映射，将Cassandra的复制因子设置为1，适用于测试环境
  } // 方法结束
} // 类定义结束