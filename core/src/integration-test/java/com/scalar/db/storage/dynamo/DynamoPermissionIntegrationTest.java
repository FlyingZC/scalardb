package com.scalar.db.storage.dynamo;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.api.DistributedStoragePermissionIntegrationTestBase;
import com.scalar.db.util.AdminTestUtils;
import com.scalar.db.util.PermissionTestUtils;
import java.util.Map;
import java.util.Properties;

public class DynamoPermissionIntegrationTest // DynamoDB存储权限集成测试类，继承自分布式存储权限集成测试基类，用于验证DynamoDB存储的权限控制功能
    extends DistributedStoragePermissionIntegrationTestBase { // 继承分布式存储权限集成测试基类，复用通用的权限测试逻辑
  @Override // 重写基类方法，提供DynamoDB特定的属性配置
  protected Properties getProperties(String testName) { // 获取测试属性配置，testName参数用于标识不同的测试场景，返回包含DynamoDB连接信息的Properties对象
    return DynamoEnv.getProperties(testName); // 调用DynamoEnv工具类获取指定测试名称的属性配置，包括endpoint、region等连接参数
  } // 方法结束

  @Override // 重写基类方法，为普通用户获取属性配置
  protected Properties getPropertiesForNormalUser(String testName) { // 获取普通用户的测试属性配置，testName参数用于标识测试场景，返回包含普通用户权限信息的Properties对象
    return DynamoEnv.getProperties(testName); // 调用DynamoEnv工具类获取指定测试名称的属性配置，DynamoDB通过IAM策略控制用户权限
  } // 方法结束

  @Override // 重写基类方法，提供表创建选项
  protected Map<String, String> getCreationOptions() { // 获取表创建时的配置选项，返回键值对映射，用于控制DynamoDB表的创建行为
    return ImmutableMap.of(DynamoAdmin.NO_SCALING, "false", DynamoAdmin.NO_BACKUP, "false"); // 返回不可变映射，设置自动扩缩容为启用、自动备份为启用，确保表具备生产环境所需的弹性能力
  } // 方法结束

  @Override // 重写基类方法，获取权限测试工具类实例
  protected PermissionTestUtils getPermissionTestUtils(String testName) { // 获取权限测试工具类，testName参数用于标识测试场景，返回专门用于DynamoDB权限验证的工具类实例
    return new DynamoPermissionTestUtils(getProperties(testName)); // 创建DynamoPermissionTestUtils实例，传入测试属性配置，用于执行DynamoDB特定的权限操作验证
  } // 方法结束

  @Override // 重写基类方法，获取管理测试工具类实例
  protected AdminTestUtils getAdminTestUtils(String testName) { // 获取管理测试工具类，testName参数用于标识测试场景，返回专门用于DynamoDB管理操作的工具类实例
    return new DynamoAdminTestUtils(getProperties(testName)); // 创建DynamoAdminTestUtils实例，传入测试属性配置，用于执行DynamoDB特定的表管理操作
  } // 方法结束
} // 类结束
