package com.scalar.db.storage.dynamo; // 包声明：DynamoDB存储后端的单CRUD操作事务集成测试

import com.scalar.db.transaction.singlecrudoperation.SingleCrudOperationTransactionIntegrationTestBase; // 导入单CRUD操作事务集成测试基类，提供通用的测试用例模板和测试框架
import java.util.Map; // 导入Map接口，用于存储DynamoDB表创建选项的键值对
import java.util.Properties; // 导入Properties类，用于存储数据库连接配置属性

public class SingleCrudOperationTransactionIntegrationTestWithDynamo // 单CRUD操作事务DynamoDB集成测试类，继承自基类，针对DynamoDB存储后端提供特定的配置实现
    extends SingleCrudOperationTransactionIntegrationTestBase { // 继承关系：复用基类的所有测试用例，只需提供DynamoDB特定的配置方法

  @Override // 重写注解：覆盖基类方法以提供DynamoDB特定的配置属性
  protected Properties getProps(String testName) { // 获取DynamoDB数据库配置属性方法，参数testName用于生成隔离的测试命名空间
    return DynamoEnv.getProperties(testName); // 调用DynamoEnv工具类获取DynamoDB连接配置，包括端点、区域、访问密钥等，并附加测试名称后缀实现测试隔离
  }

  @Override // 重写注解：覆盖基类方法以提供DynamoDB特定的表创建选项
  protected Map<String, String> getCreationOptions() { // 获取DynamoDB表创建选项方法，返回用于控制表创建行为的配置映射
    return DynamoEnv.getCreationOptions(); // 调用DynamoEnv工具类获取表创建选项，如禁用自动扩展和备份等DynamoDB特定配置
  } // 类定义结束
}
