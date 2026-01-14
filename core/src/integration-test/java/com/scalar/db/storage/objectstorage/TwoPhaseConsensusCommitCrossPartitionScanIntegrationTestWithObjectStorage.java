package com.scalar.db.storage.objectstorage;

import com.scalar.db.transaction.consensuscommit.ConsensusCommitConfig;
import com.scalar.db.transaction.consensuscommit.TwoPhaseConsensusCommitCrossPartitionScanIntegrationTestBase;
import java.util.Properties;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

public class TwoPhaseConsensusCommitCrossPartitionScanIntegrationTestWithObjectStorage extends TwoPhaseConsensusCommitCrossPartitionScanIntegrationTestBase { // 跨分区扫描集成测试类，专门针对ObjectStorage存储的两阶段共识提交场景，继承自基础测试类以复用跨分区扫描的测试逻辑

  @Override
  protected Properties getProps1(String testName) { // 重写获取第一个测试配置属性的方法，用于设置ObjectStorage环境下的两阶段共识提交配置
    Properties properties = ConsensusCommitObjectStorageEnv.getProperties(testName); // 从ObjectStorage环境获取基础属性配置，传入测试名称以生成特定配置
    properties.setProperty(ConsensusCommitConfig.ISOLATION_LEVEL, "SERIALIZABLE"); // 设置隔离级别为SERIALIZABLE（可序列化），确保跨分区扫描时的事务隔离性
    return properties; // 返回配置完成的Properties对象
  }

  @Test
  @Override
  @Disabled("Cross-partition scan with ordering is not supported in Object Storage")
  public void scan_ScanWithOrderingGivenForCommittedRecord_ShouldReturnRecords() {} // 禁用的测试方法，因为ObjectStorage不支持带排序的跨分区扫描，该方法本应验证对已提交记录进行带排序的扫描操作
}
