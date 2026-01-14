package com.scalar.db.storage.cosmos;

import com.scalar.db.transaction.singlecrudoperation.SingleCrudOperationTransactionIntegrationTestBase;
import java.util.Map;
import java.util.Properties;

public class SingleCrudOperationTransactionIntegrationTestWithCosmos // 单次CRUD操作事务集成测试针对Cosmos存储实现，继承自基础测试类以复用通用的单次CRUD事务测试逻辑，专门用于验证ScalarDB在Cosmos DB环境下的单次CRUD操作事务功能正确性
    extends SingleCrudOperationTransactionIntegrationTestBase { // 继承单次CRUD操作事务集成测试基类，该基类提供了针对单次CRUD操作（如单次put、get、delete等）的事务测试用例，通过继承可以确保Cosmos存储实现与其他存储实现遵循相同的单次CRUD事务语义

  @Override // 重写基类方法以提供Cosmos特定的配置属性
  protected Properties getProps(String testName) { // 获取测试所需的Cosmos DB配置属性，包括连接字符串、密钥、数据库名称等连接信息，参数testName用于可能的测试特定配置区分
    return CosmosEnv.getProperties(testName); // 调用CosmosEnv工具类获取预配置的Cosmos DB属性，该工具类负责管理测试环境的配置信息，确保测试能够连接到正确的Cosmos DB实例
  }

  @Override // 重写基类方法以提供Cosmos特定的创建选项
  protected Map<String, String> getCreationOptions() { // 获取创建Cosmos DB表或容器时的特定选项，如吞吐量设置、索引策略等，这些选项会影响Cosmos DB容器的创建方式和性能特性
    return CosmosEnv.getCreationOptions(); // 调用CosmosEnv工具类获取预配置的创建选项，这些选项经过优化以确保测试环境的容器配置适合集成测试场景
  }
}
