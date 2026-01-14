package com.scalar.db.storage.multistorage;

import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.storage.cassandra.CassandraAdmin;
import com.scalar.db.transaction.consensuscommit.ConsensusCommitNullMetadataIntegrationTestBase;
import com.scalar.db.transaction.consensuscommit.ConsensusCommitTestUtils;
import com.scalar.db.transaction.consensuscommit.Coordinator;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;

public class ConsensusCommitNullMetadataIntegrationTestWithMultiStorage // 多存储环境下的Consensus Commit空元数据集成测试类，继承自基础测试类，用于测试在多存储配置下Consensus Commit协议处理空元数据场景的行为
    extends ConsensusCommitNullMetadataIntegrationTestBase { // 继承Consensus Commit空元数据集成测试基类，复用基础测试逻辑

  @Override // 重写父类方法，提供多存储环境的配置属性
  protected Properties getProperties(String testName) { // 获取测试配置属性，参数testName用于区分不同测试的配置，返回包含多存储配置的Properties对象
    Properties properties = new Properties(); // 创建Properties对象用于存储数据库配置信息
    properties.setProperty(DatabaseConfig.STORAGE, "multi-storage"); // 设置存储类型为multi-storage，启用多存储功能

    // Define storages, cassandra and jdbc
    properties.setProperty(MultiStorageConfig.STORAGES, "cassandra,jdbc"); // 定义使用的存储类型为Cassandra和JDBC两种存储

    Properties propertiesForCassandra = MultiStorageEnv.getPropertiesForCassandra(testName); // 从MultiStorageEnv获取Cassandra存储的配置属性，使用testName作为参数
    for (String propertyName : propertiesForCassandra.stringPropertyNames()) { // 遍历Cassandra配置的所有属性名
      properties.setProperty( // 将Cassandra配置属性设置到主配置对象中，属性名加上前缀以区分不同存储
          MultiStorageConfig.STORAGES // 使用存储配置前缀
              + ".cassandra." // 添加Cassandra存储标识
              + propertyName.substring(DatabaseConfig.PREFIX.length()), // 去除原始配置的前缀，只保留属性名部分
          propertiesForCassandra.getProperty(propertyName)); // 获取属性值并设置到主配置中
    }

    Properties propertiesForJdbc = MultiStorageEnv.getPropertiesForJdbc(testName); // 从MultiStorageEnv获取JDBC存储的配置属性，使用testName作为参数
    for (String propertyName : propertiesForJdbc.stringPropertyNames()) { // 遍历JDBC配置的所有属性名
      properties.setProperty( // 将JDBC配置属性设置到主配置对象中，属性名加上前缀以区分不同存储
          MultiStorageConfig.STORAGES // 使用存储配置前缀
              + ".jdbc." // 添加JDBC存储标识
              + propertyName.substring(DatabaseConfig.PREFIX.length()), // 去除原始配置的前缀，只保留属性名部分
          propertiesForJdbc.getProperty(propertyName)); // 获取属性值并设置到主配置中
    }

    // Define namespace mapping from namespace1 to cassandra, from namespace2 to jdbc, and from
    // the coordinator namespace to cassandra
    properties.setProperty( // 设置命名空间映射，将不同的命名空间分配到不同的存储后端
        MultiStorageConfig.NAMESPACE_MAPPING, // 配置命名空间映射属性
        namespace1 + ":cassandra," + namespace2 + ":jdbc," + Coordinator.NAMESPACE + ":cassandra"); // 将namespace1映射到Cassandra，namespace2映射到JDBC，协调器命名空间映射到Cassandra

    // The default storage is cassandra
    properties.setProperty(MultiStorageConfig.DEFAULT_STORAGE, "cassandra"); // 设置默认存储为Cassandra，当命名空间未映射时使用此默认存储

    // Add testName as a metadata schema suffix
    properties.setProperty( // 设置系统命名空间名称，用于存储元数据
        DatabaseConfig.SYSTEM_NAMESPACE_NAME, // 配置系统命名空间名称属性
        DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME + "_" + testName); // 在默认系统命名空间名称后添加测试名后缀，避免不同测试间的元数据冲突

    // Metadata cache expiration time
    properties.setProperty(DatabaseConfig.METADATA_CACHE_EXPIRATION_TIME_SECS, "1"); // 设置元数据缓存过期时间为1秒，便于测试缓存失效场景

    return ConsensusCommitTestUtils.loadConsensusCommitProperties(properties); // 加载Consensus Commit相关配置并返回完整的Properties对象
  }

  @Override // 重写父类方法，提供存储创建选项
  protected Map<String, String> getCreationOptions() { // 获取存储创建选项，返回包含创建参数的Map对象
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 返回只包含Cassandra复制因子的Map，设置为1表示单副本，用于测试环境
  }
}
