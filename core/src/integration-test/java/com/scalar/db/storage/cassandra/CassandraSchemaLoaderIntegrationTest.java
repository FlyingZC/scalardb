package com.scalar.db.storage.cassandra;

import com.google.common.collect.ImmutableList;
import com.google.common.util.concurrent.Uninterruptibles;
import com.scalar.db.schemaloader.SchemaLoaderIntegrationTestBase;
import com.scalar.db.util.AdminTestUtils;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

public class CassandraSchemaLoaderIntegrationTest extends SchemaLoaderIntegrationTestBase { // Cassandra数据库的Schema Loader集成测试类，继承自SchemaLoaderIntegrationTestBase基类，用于测试Cassandra数据库的Schema加载功能

  @Override
  protected Properties getProperties(String testName) { // 获取Cassandra测试环境的配置属性，参数testName用于标识测试名称以便获取对应的配置
    return ConsensusCommitCassandraEnv.getProperties(testName); // 调用ConsensusCommitCassandraEnv获取Cassandra环境的属性配置，包含连接信息等
  }

  @Override
  protected AdminTestUtils getAdminTestUtils(String testName) { // 获取Cassandra管理工具类实例，用于执行数据库管理操作如创建表、删除表等，参数testName用于标识测试名称
    return new CassandraAdminTestUtils(getProperties(testName)); // 创建CassandraAdminTestUtils实例，传入从getProperties获取的配置属性
  }

  @Override
  protected List<String> getCommandArgsForCreation(Path configFilePath, Path schemaFilePath) // 获取创建Schema时Schema Loader命令行参数，configFilePath为配置文件路径，schemaFilePath为Schema文件路径
      throws Exception { // 声明可能抛出异常
    return ImmutableList.<String>builder() // 创建不可变列表构建器，用于构建命令行参数列表
        .addAll(super.getCommandArgsForCreation(configFilePath, schemaFilePath)) // 添加父类提供的创建命令参数，包括配置文件和Schema文件路径等基础参数
        .add("--replication-factor=1") // 添加Cassandra特有的复制因子参数，设置为1表示单副本复制，适用于测试环境
        .build(); // 构建不可变列表并返回
  }

  @Override
  protected List<String> getCommandArgsForReparation(Path configFilePath, Path schemaFilePath) { // 获取修复Schema时Schema Loader命令行参数，configFilePath为配置文件路径，schemaFilePath为Schema文件路径
    return ImmutableList.<String>builder() // 创建不可变列表构建器，用于构建命令行参数列表
        .addAll(super.getCommandArgsForReparation(configFilePath, schemaFilePath)) // 添加父类提供的修复命令参数，包括配置文件和Schema文件路径等基础参数
        .add("--replication-factor=1") // 添加Cassandra特有的复制因子参数，设置为1表示单副本复制，适用于测试环境
        .build(); // 构建不可变列表并返回
  }

  @Override
  protected void waitForCreationIfNecessary() { // 在必要时等待Schema创建完成，用于处理Cassandra元数据传播延迟问题
    // In some of the tests, we modify metadata in one Cassandra cluster session (via the
    // Schema Loader) and verify if such metadata were updated by using another session (via the
    // CassandraAdminTestUtils). But it takes some time for metadata change to be propagated from
    // one session to the other, so we need to wait
    Uninterruptibles.sleepUninterruptibly(2, TimeUnit.SECONDS); // 使用Google Guava的Uninterruptibles工具类进行不可中断的休眠，等待2秒钟以确保Cassandra集群的元数据变更从一个会话传播到另一个会话
  }

  @Override
  protected List<String> getCommandArgsForUpgrade(Path configFilePath) { // 获取升级Schema时Schema Loader命令行参数，configFilePath为配置文件路径
    return ImmutableList.<String>builder() // 创建不可变列表构建器，用于构建命令行参数列表
        .addAll(super.getCommandArgsForUpgrade(configFilePath)) // 添加父类提供的升级命令参数，包括配置文件路径等基础参数
        .add("--replication-factor=1") // 添加Cassandra特有的复制因子参数，设置为1表示单副本复制，适用于测试环境
        .build(); // 构建不可变列表并返回
  }

  @Override
  protected boolean isTimestampTypeSupported() { // 检查Cassandra是否支持时间戳类型，用于判断是否需要跳过涉及时间戳类型的测试
    return false; // 返回false表示Cassandra不支持时间戳类型，因此相关测试会被跳过
  }
}
