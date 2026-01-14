package com.scalar.db.storage.objectstorage; // 指定该类属于ObjectStorage存储实现的测试包

import com.scalar.db.transaction.consensuscommit.ConsensusCommitConfig; // 导入共识提交配置类，用于配置事务隔离级别等参数
import com.scalar.db.transaction.consensuscommit.ConsensusCommitCrossPartitionScanIntegrationTestBase; // 导入跨分区扫描集成测试基类，提供通用的测试逻辑
import java.util.Properties; // 导入Java Properties类，用于存储配置属性
import org.junit.jupiter.api.Disabled; // 导入JUnit5的Disabled注解，用于标记禁用的测试方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法

public class ConsensusCommitCrossPartitionScanIntegrationTestWithObjectStorage // 定义针对ObjectStorage的共识提交跨分区扫描集成测试类，继承自通用测试基类以复用测试逻辑
    extends ConsensusCommitCrossPartitionScanIntegrationTestBase { // 继承跨分区扫描集成测试基类，该基类提供了跨分区扫描的通用测试用例

  @Override // 重写父类的getProps方法，为ObjectStorage提供特定的配置属性
  protected Properties getProps(String testName) { // 获取测试配置属性，参数testName用于标识测试名称，返回包含ObjectStorage特定配置的Properties对象
    Properties properties = ConsensusCommitObjectStorageEnv.getProperties(testName); // 从ObjectStorage环境配置中获取基础属性，testName用于区分不同测试的配置
    properties.setProperty(ConsensusCommitConfig.ISOLATION_LEVEL, "SERIALIZABLE"); // 设置事务隔离级别为SERIALIZABLE，这是最严格的隔离级别，确保跨分区扫描的事务一致性
    return properties; // 返回配置完成的Properties对象，供测试框架使用
  }

  @Test // 标记这是一个测试方法，JUnit5会自动执行该方法
  @Override // 重写父类的测试方法，针对ObjectStorage的特定行为进行测试
  @Disabled("Cross-partition scan with ordering is not supported in Object Storage") // 禁用该测试方法，因为ObjectStorage不支持带排序的跨分区扫描，这是ObjectStorage实现的限制
  public void scan_CrossPartitionScanWithOrderingGivenForCommittedRecord_ShouldReturnRecords() {} // 测试方法为空，因为该功能在ObjectStorage中不支持，方法声明仅用于保持接口一致性
}
