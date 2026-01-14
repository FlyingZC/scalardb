package com.scalar.db.storage.multistorage; // 多存储集成测试包，用于测试多存储架构下的Schema加载功能

import com.google.common.collect.ImmutableList; // 导入Google Guava的不可变列表工具类
import com.google.common.util.concurrent.Uninterruptibles; // 导入Google Guava的不可中断并发工具类，用于线程休眠
import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB数据库配置类
import com.scalar.db.schemaloader.SchemaLoaderIntegrationTestBase; // 导入Schema加载器集成测试基类
import com.scalar.db.transaction.consensuscommit.ConsensusCommitTestUtils; // 导入一致性提交事务测试工具类
import com.scalar.db.transaction.consensuscommit.Coordinator; // 导入一致性提交协调器类
import com.scalar.db.util.AdminTestUtils; // 导入管理测试工具类
import java.nio.file.Path; // 导入Java NIO路径类
import java.util.List; // 导入Java列表接口
import java.util.Properties; // 导入Java属性类
import java.util.concurrent.TimeUnit; // 导入Java并发时间单位枚举

public class MultiStorageSchemaLoaderIntegrationTest extends SchemaLoaderIntegrationTestBase { // 多存储Schema加载器集成测试类，继承自Schema加载器集成测试基类，用于测试多存储环境下的Schema加载、创建、修复和升级功能
  @Override // 重写父类方法，获取测试所需的配置属性
  protected Properties getProperties(String testName) { // 获取多存储环境下的配置属性，参数testName为测试名称，用于区分不同测试的配置
    Properties properties = new Properties(); // 创建新的属性对象，用于存储所有配置
    properties.setProperty(DatabaseConfig.STORAGE, "multi-storage"); // 设置存储类型为多存储模式

    // Define storages, cassandra and jdbc // 定义使用的存储后端，包括Cassandra和JDBC数据库
    properties.setProperty(MultiStorageConfig.STORAGES, "cassandra,jdbc"); // 配置多存储的存储后端列表，使用逗号分隔

    Properties propertiesForCassandra = MultiStorageEnv.getPropertiesForCassandra(testName); // 获取Cassandra存储的配置属性，传入测试名称以生成唯一配置
    for (String propertyName : propertiesForCassandra.stringPropertyNames()) { // 遍历Cassandra配置的所有属性名
      properties.setProperty( // 将Cassandra属性设置到主配置中
              MultiStorageConfig.STORAGES // 使用多存储配置前缀
                      + ".cassandra." // 添加Cassandra存储标识符
                      + propertyName.substring(DatabaseConfig.PREFIX.length()), // 移除原始属性前缀，只保留属性名部分
              propertiesForCassandra.getProperty(propertyName)); // 获取属性值并设置到主配置中
    }

    Properties propertiesForJdbc = MultiStorageEnv.getPropertiesForJdbc(testName); // 获取JDBC存储的配置属性，传入测试名称以生成唯一配置
    for (String propertyName : propertiesForJdbc.stringPropertyNames()) { // 遍历JDBC配置的所有属性名
      properties.setProperty( // 将JDBC属性设置到主配置中
              MultiStorageConfig.STORAGES // 使用多存储配置前缀
                      + ".jdbc." // 添加JDBC存储标识符
                      + propertyName.substring(DatabaseConfig.PREFIX.length()), // 移除原始属性前缀，只保留属性名部分
              propertiesForJdbc.getProperty(propertyName)); // 获取属性值并设置到主配置中
    }

    // Define namespace mapping from namespace1 to cassandra, from namespace2 to jdbc, and from // 定义命名空间映射规则，将namespace1映射到Cassandra，将namespace2映射到JDBC，并将协调器命名空间映射到Cassandra
    // the coordinator namespace to cassandra // 协调器命名空间也映射到Cassandra存储
    properties.setProperty( // 设置命名空间映射配置
            MultiStorageConfig.NAMESPACE_MAPPING, // 使用多存储命名空间映射配置键
            namespace1 + ":cassandra," + namespace2 + ":jdbc," + Coordinator.NAMESPACE + ":cassandra"); // 配置映射规则：namespace1->cassandra, namespace2->jdbc, 协调器命名空间->cassandra

    // The default storage is cassandra // 设置默认存储后端为Cassandra
    properties.setProperty(MultiStorageConfig.DEFAULT_STORAGE, "cassandra"); // 配置默认存储为Cassandra，当命名空间未映射时使用

    // Add testName as a metadata schema suffix // 添加测试名称作为元数据Schema后缀，避免不同测试间的Schema冲突
    properties.setProperty( // 设置系统命名空间名称
            DatabaseConfig.SYSTEM_NAMESPACE_NAME, // 使用系统命名空间配置键
            DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME + "_" + testName); // 在默认系统命名空间后追加测试名称作为后缀

    // Add testName as a coordinator schema suffix // 添加测试名称作为协调器Schema后缀，确保协调器表的隔离性
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties, testName); // 调用一致性提交测试工具方法，为协调器命名空间添加测试名称后缀

    // Metadata cache expiration time // 设置元数据缓存过期时间，用于测试缓存刷新功能
    properties.setProperty(DatabaseConfig.METADATA_CACHE_EXPIRATION_TIME_SECS, "1"); // 配置元数据缓存过期时间为1秒，便于测试缓存失效场景

    return properties; // 返回完整的多存储配置属性对象
  }

  @Override // 重写父类方法，获取管理测试工具实例
  protected AdminTestUtils getAdminTestUtils(String testName) { // 获取多存储环境的管理测试工具，参数testName为测试名称
    Properties propertiesForCassandra = MultiStorageEnv.getPropertiesForCassandra(testName); // 获取Cassandra存储的配置属性
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(propertiesForCassandra, testName); // 为Cassandra配置的协调器命名空间添加测试名称后缀

    Properties propertiesForJdbc = MultiStorageEnv.getPropertiesForJdbc(testName); // 获取JDBC存储的配置属性
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(propertiesForJdbc, testName); // 为JDBC配置的协调器命名空间添加测试名称后缀

    return new MultiStorageAdminTestUtils(propertiesForCassandra, propertiesForJdbc); // 返回多存储管理测试工具实例，传入Cassandra和JDBC的配置属性
  }

  @Override // 重写父类方法，获取Schema创建命令参数
  protected List<String> getCommandArgsForCreation(Path configFilePath, Path schemaFilePath) // 获取创建Schema的命令行参数列表，参数为配置文件路径和Schema文件路径
          throws Exception { // 声明可能抛出异常
    return ImmutableList.<String>builder() // 创建不可变列表构建器
            .addAll(super.getCommandArgsForCreation(configFilePath, schemaFilePath)) // 添加父类返回的基础创建命令参数
            .add("--replication-factor=1") // 添加复制因子参数，设置为1，用于测试环境
            .build(); // 构建不可变列表并返回
  }

  @Override // 重写父类方法，获取Schema修复命令参数
  protected List<String> getCommandArgsForReparation(Path configFilePath, Path schemaFilePath) { // 获取修复Schema的命令行参数列表，参数为配置文件路径和Schema文件路径
    return ImmutableList.<String>builder() // 创建不可变列表构建器
            .addAll(super.getCommandArgsForReparation(configFilePath, schemaFilePath)) // 添加父类返回的基础修复命令参数
            .add("--replication-factor=1") // 添加复制因子参数，设置为1，用于测试环境
            .build(); // 构建不可变列表并返回
  }

  @Override // 重写父类方法，获取Schema升级命令参数
  protected List<String> getCommandArgsForUpgrade(Path configFilePath) { // 获取升级Schema的命令行参数列表，参数为配置文件路径
    return ImmutableList.<String>builder() // 创建不可变列表构建器
            .addAll(super.getCommandArgsForUpgrade(configFilePath)) // 添加父类返回的基础升级命令参数
            .add("--replication-factor=1") // 添加复制因子参数，设置为1，用于测试环境
            .build(); // 构建不可变列表并返回
  }

  @Override // 重写父类方法，在必要时等待Schema创建完成
  protected void waitForCreationIfNecessary() { // 等待Schema创建完成的方法，用于处理多存储环境下的元数据传播延迟
    // In some of the tests, we modify metadata in one Cassandra cluster session (via the // 在某些测试中，我们通过Schema Loader在一个Cassandra集群会话中修改元数据
    // Schema Loader) and verify if such metadata were updated by using another session (via the // 然后通过另一个会话（通过MultiStorageAdminTestUtils）验证元数据是否已更新
    // MultiStorageAdminTestUtils). But it takes some time for metadata change to be propagated from // 但是元数据变更从一个会话传播到另一个会话需要一些时间
    // one session to the other, so we need to wait // 因此我们需要等待一段时间
    Uninterruptibles.sleepUninterruptibly(2, TimeUnit.SECONDS); // 使用不可中断休眠方法，等待2秒，确保元数据变更在Cassandra集群中完成传播
  }

  @Override // 重写父类方法，检查是否支持时间戳类型
  protected boolean isTimestampTypeSupported() { // 检查当前存储是否支持时间戳数据类型
    return false; // 返回false，表示多存储环境不支持时间戳类型
  } // 类结束大括号
}