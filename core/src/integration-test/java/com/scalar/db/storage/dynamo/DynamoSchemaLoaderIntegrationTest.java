package com.scalar.db.storage.dynamo;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.scalar.db.schemaloader.SchemaLoaderIntegrationTestBase;
import com.scalar.db.util.AdminTestUtils;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;

public class DynamoSchemaLoaderIntegrationTest extends SchemaLoaderIntegrationTestBase { // DynamoDB的Schema加载器集成测试类，继承自SchemaLoaderIntegrationTestBase基类，用于测试DynamoDB存储后端的schema加载功能

  @Override
  protected Properties getProperties(String testName) { // 获取测试用的配置属性对象，参数testName用于标识不同的测试场景
    return ConsensusCommitDynamoEnv.getProperties(testName); // 通过ConsensusCommitDynamoEnv获取DynamoDB环境下的配置属性，包含连接信息、认证信息等
  }

  @Override
  protected AdminTestUtils getAdminTestUtils(String testName) { // 获取用于管理测试的工具类实例，参数testName用于标识不同的测试场景
    return new DynamoAdminTestUtils(getProperties(testName)); // 创建DynamoAdminTestUtils实例，传入配置属性用于执行DynamoDB的管理操作
  }

  @Override
  protected List<String> getCommandArgsForCreation(Path configFilePath, Path schemaFilePath) // 获取创建schema时的命令行参数列表，参数configFilePath是配置文件路径，schemaFilePath是schema文件路径
      throws Exception { // 可能抛出异常
    return ImmutableList.<String>builder() // 创建不可变列表的构建器，用于构建命令行参数列表
        .addAll(super.getCommandArgsForCreation(configFilePath, schemaFilePath)) // 添加父类提供的创建命令参数，包括配置文件路径和schema文件路径
        .add("--no-scaling") // 添加--no-scaling参数，表示不启用自动扩容功能
        .add("--no-backup") // 添加--no-backup参数，表示不启用备份功能
        .build(); // 构建并返回不可变的命令行参数列表
  }

  @Override
  protected List<String> getCommandArgsForReparation(Path configFilePath, Path schemaFilePath) { // 获取修复schema时的命令行参数列表，参数configFilePath是配置文件路径，schemaFilePath是schema文件路径
    return ImmutableList.<String>builder() // 创建不可变列表的构建器，用于构建命令行参数列表
        .addAll(super.getCommandArgsForReparation(configFilePath, schemaFilePath)) // 添加父类提供的修复命令参数，包括配置文件路径和schema文件路径
        .add("--no-scaling") // 添加--no-scaling参数，表示不启用自动扩容功能
        .add("--no-backup") // 添加--no-backup参数，表示不启用备份功能
        .build(); // 构建并返回不可变的命令行参数列表
  }

  @Override
  protected List<String> getCommandArgsForUpgrade(Path configFilePath) { // 获取升级schema时的命令行参数列表，参数configFilePath是配置文件路径
    return ImmutableList.<String>builder() // 创建不可变列表的构建器，用于构建命令行参数列表
        .addAll(super.getCommandArgsForUpgrade(configFilePath)) // 添加父类提供的升级命令参数，包括配置文件路径
        .add("--no-backup") // 添加--no-backup参数，表示不启用备份功能
        .build(); // 构建并返回不可变的命令行参数列表
  }

  @Override
  protected Map<String, String> storageOption() { // 获取存储选项映射，用于配置DynamoDB特定的存储选项
    return ImmutableMap.<String, String>builder() // 创建不可变映射的构建器，用于构建存储选项映射
        .put(DynamoAdmin.NO_BACKUP, "true") // 添加NO_BACKUP选项，设置为true表示不启用备份功能
        .put(DynamoAdmin.NO_SCALING, "true") // 添加NO_SCALING选项，设置为true表示不启用自动扩容功能
        .build(); // 构建并返回不可变的存储选项映射
  }
}
