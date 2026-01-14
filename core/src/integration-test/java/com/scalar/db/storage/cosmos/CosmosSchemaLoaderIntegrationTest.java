package com.scalar.db.storage.cosmos;

import com.scalar.db.schemaloader.SchemaLoaderIntegrationTestBase;
import com.scalar.db.util.AdminTestUtils;
import java.util.Properties;

public class CosmosSchemaLoaderIntegrationTest extends SchemaLoaderIntegrationTestBase { // Cosmos数据库Schema加载器集成测试类，继承自SchemaLoaderIntegrationTestBase基类，用于测试Cosmos存储的Schema加载功能

  @Override
  protected Properties getProperties(String testName) { // 获取Cosmos数据库连接配置属性，重写父类方法，参数testName用于区分不同测试场景的配置
    return ConsensusCommitCosmosEnv.getProperties(testName); // 调用ConsensusCommitCosmosEnv工具类获取测试所需的Cosmos数据库属性配置
  }

  @Override
  protected AdminTestUtils getAdminTestUtils(String testName) { // 获取AdminTestUtils实例用于执行数据库管理操作，重写父类方法，参数testName用于区分不同测试场景
    return new CosmosAdminTestUtils(getProperties(testName)); // 创建CosmosAdminTestUtils实例，传入从getProperties方法获取的配置属性
  }
}
