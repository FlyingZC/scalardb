package com.scalar.db.storage.multistorage; // 多存储集成测试包，包含针对多存储场景的测试类

import com.scalar.db.config.DatabaseConfig; // 数据库配置类，用于配置数据库连接和属性
import com.scalar.db.storage.cassandra.CassandraAdmin; // Cassandra管理类，用于管理Cassandra数据库操作
import com.scalar.db.transaction.consensuscommit.ConsensusCommitSpecificIntegrationTestBase; // 共识提交特定集成测试基类，提供多存储特定功能的测试基础
import com.scalar.db.transaction.consensuscommit.ConsensusCommitTestUtils; // 共识提交测试工具类，提供测试相关的辅助方法
import com.scalar.db.transaction.consensuscommit.Coordinator; // 协调器类，用于协调分布式事务的提交过程
import java.util.Collections; // Java集合工具类，提供不可变集合的创建方法
import java.util.Map; // Java Map接口，用于存储键值对
import java.util.Properties; // Java Properties类，用于存储配置属性

public class ConsensusCommitSpecificIntegrationTestWithMultiStorage // 多存储特定集成测试类，继承自共识提交特定集成测试基类，用于测试多存储环境下的共识提交功能
    extends ConsensusCommitSpecificIntegrationTestBase { // 继承共识提交特定集成测试基类，复用基础测试功能

  @Override // 重写父类方法，提供多存储环境下的属性配置
  protected Properties getProperties(String testName) { // 获取测试属性配置，参数testName为测试名称，返回配置属性对象
    Properties properties = new Properties(); // 创建新的属性对象，用于存储数据库配置
    properties.setProperty(DatabaseConfig.STORAGE, "multi-storage"); // 设置存储类型为多存储模式

    // Define storages, cassandra and jdbc
    properties.setProperty(MultiStorageConfig.STORAGES, "cassandra,jdbc"); // 配置使用的存储类型为Cassandra和JDBC

    Properties propertiesForCassandra = MultiStorageEnv.getPropertiesForCassandra(testName); // 获取Cassandra的配置属性，使用测试名称作为参数
    for (String propertyName : propertiesForCassandra.stringPropertyNames()) { // 遍历Cassandra配置的所有属性名
      properties.setProperty( // 将Cassandra的属性设置到主属性对象中
          MultiStorageConfig.STORAGES // 添加存储配置前缀
              + ".cassandra." // 添加Cassandra存储标识
              + propertyName.substring(DatabaseConfig.PREFIX.length()), // 去除属性名中的数据库配置前缀，保留实际的属性名
          propertiesForCassandra.getProperty(propertyName)); // 获取对应的属性值并设置
    }

    Properties propertiesForJdbc = MultiStorageEnv.getPropertiesForJdbc(testName); // 获取JDBC的配置属性，使用测试名称作为参数
    for (String propertyName : propertiesForJdbc.stringPropertyNames()) { // 遍历JDBC配置的所有属性名
      properties.setProperty( // 将JDBC的属性设置到主属性对象中
          MultiStorageConfig.STORAGES // 添加存储配置前缀
              + ".jdbc." // 添加JDBC存储标识
              + propertyName.substring(DatabaseConfig.PREFIX.length()), // 去除属性名中的数据库配置前缀，保留实际的属性名
          propertiesForJdbc.getProperty(propertyName)); // 获取对应的属性值并设置
    }

    // Define namespace mapping from namespace1 to cassandra, from namespace2 to jdbc, and from
    // the coordinator namespace to cassandra
    properties.setProperty( // 设置命名空间映射配置
        MultiStorageConfig.NAMESPACE_MAPPING, // 命名空间映射配置键
        namespace1 + ":cassandra," + namespace2 + ":jdbc," + Coordinator.NAMESPACE + ":cassandra"); // 将namespace1映射到Cassandra，namespace2映射到JDBC，协调器命名空间映射到Cassandra

    // The default storage is cassandra
    properties.setProperty(MultiStorageConfig.DEFAULT_STORAGE, "cassandra"); // 设置默认存储为Cassandra

    // Add testName as a metadata schema suffix
    properties.setProperty( // 设置系统命名空间名称，用于元数据存储
        DatabaseConfig.SYSTEM_NAMESPACE_NAME, // 系统命名空间名称配置键
        DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME + "_" + testName); // 在默认系统命名空间后添加测试名称作为后缀，避免测试间冲突

    // Metadata cache expiration time
    properties.setProperty(DatabaseConfig.METADATA_CACHE_EXPIRATION_TIME_SECS, "1"); // 设置元数据缓存过期时间为1秒，确保测试中能及时获取最新元数据

    return ConsensusCommitTestUtils.loadConsensusCommitProperties(properties); // 加载共识提交相关的属性配置并返回
  }

  @Override // 重写父类方法，提供存储创建选项
  protected Map<String, String> getCreationOptions() { // 获取存储创建选项，返回键值对映射
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 返回只包含Cassandra复制因子为1的配置，用于测试环境
  }
} // 类结束，多存储特定集成测试类定义完毕
