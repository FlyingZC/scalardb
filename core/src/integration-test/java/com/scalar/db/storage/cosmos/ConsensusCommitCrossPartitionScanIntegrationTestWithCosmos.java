package com.scalar.db.storage.cosmos; // 定义Cosmos DB存储包，用于Cosmos数据库相关的集成测试

import com.scalar.db.transaction.consensuscommit.ConsensusCommitConfig; // 导入ConsensusCommit配置类，用于配置共识提交事务的隔离级别等参数
import com.scalar.db.transaction.consensuscommit.ConsensusCommitCrossPartitionScanIntegrationTestBase; // 导入跨分区扫描集成测试基类，提供跨分区扫描的测试框架
import java.util.Map; // 导入Map接口，用于存储键值对集合
import java.util.Properties; // 导入Properties类，用于配置属性管理
import org.junit.jupiter.api.Disabled; // 导入Disabled注解，用于标记禁用的测试方法
import org.junit.jupiter.api.Test; // 导入Test注解，用于标记测试方法

public class ConsensusCommitCrossPartitionScanIntegrationTestWithCosmos // 定义Cosmos DB的ConsensusCommit跨分区扫描集成测试类，用于验证在Cosmos DB环境下共识提交协议的跨分区扫描功能
    extends ConsensusCommitCrossPartitionScanIntegrationTestBase { // 继承跨分区扫描集成测试基类，复用测试逻辑和断言方法

  @Override // 重写父类方法，提供Cosmos DB特定的属性配置
  protected Properties getProps(String testName) { // 获取测试属性配置方法，参数为测试名称，返回配置属性对象
    Properties properties = ConsensusCommitCosmosEnv.getProperties(testName); // 从Cosmos环境获取基础属性配置，包括连接信息、认证凭证等
    properties.setProperty(ConsensusCommitConfig.ISOLATION_LEVEL, "SERIALIZABLE"); // 设置事务隔离级别为SERIALIZABLE，确保最高级别的数据一致性隔离
    return properties; // 返回配置完成的Properties对象，供测试使用
  }

  @Override // 重写父类方法，提供Cosmos DB特定的创建选项
  protected Map<String, String> getCreationOptions() { // 获取表创建选项方法，返回包含创建参数的Map集合
    return ConsensusCommitCosmosEnv.getCreationOptions(); // 返回Cosmos环境的创建选项，包含吞吐量、索引等配置参数
  }

  @Test // 标记为测试方法，由JUnit执行
  @Override // 重写父类测试方法，针对Cosmos DB进行特定实现
  @Disabled("Cross partition scan with ordering is not supported in Cosmos DB") // 禁用该测试，因为Cosmos DB不支持带排序的跨分区扫描功能
  public void scan_CrossPartitionScanWithOrderingGivenForCommittedRecord_ShouldReturnRecords() {} // 空实现，测试被禁用，方法体为空
}