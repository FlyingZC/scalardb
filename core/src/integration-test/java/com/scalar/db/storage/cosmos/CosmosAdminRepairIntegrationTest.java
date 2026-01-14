package com.scalar.db.storage.cosmos;

import static org.assertj.core.api.Assertions.assertThatCode;

import com.scalar.db.api.DistributedStorageAdminRepairIntegrationTestBase;
import com.scalar.db.exception.storage.ExecutionException;
import java.util.Map;
import java.util.Properties;
import org.junit.jupiter.api.Test;

public class CosmosAdminRepairIntegrationTest // Cosmos数据库管理修复功能的集成测试类，继承自分布式存储管理修复集成测试基类，用于验证Cosmos存储的表修复功能是否正常工作
    extends DistributedStorageAdminRepairIntegrationTestBase {

  @Override // 重写父类方法，获取测试属性配置
  protected Properties getProperties(String testName) { // 根据测试名称获取Cosmos环境配置属性，包括连接信息、认证凭据等
    return CosmosEnv.getProperties(testName); // 调用CosmosEnv工具类获取指定测试名称的属性配置
  }

  @Override // 重写父类方法，获取创建选项
  protected Map<String, String> getCreationOptions() { // 获取Cosmos表创建时的配置选项，如吞吐量、索引策略等
    return CosmosEnv.getCreationOptions(); // 调用CosmosEnv工具类获取创建选项映射
  }

  @Override // 重写父类方法，初始化测试环境
  protected void initialize(String testName) throws Exception { // 初始化测试环境，设置Cosmos管理工具和测试配置
    super.initialize(testName); // 调用父类初始化方法，执行通用的环境初始化逻辑
    adminTestUtils = new CosmosAdminTestUtils(getProperties(testName)); // 创建Cosmos管理测试工具实例，用于后续的存储过程操作
  }

  @Test // 标记为JUnit测试方法
  public void repairTable_ForTableWithoutStoredProcedure_ShouldCreateStoredProcedure() // 测试方法：验证当表没有存储过程时，repairTable方法应该能够创建存储过程
      throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 准备阶段：删除表的存储过程以模拟修复场景
    CosmosAdminTestUtils cosmosAdminTestUtils = (CosmosAdminTestUtils) adminTestUtils; // 将管理测试工具转换为Cosmos专用类型，以便调用Cosmos特定方法
    cosmosAdminTestUtils.getTableStoredProcedure(getNamespace(), getTable()).delete(); // 获取指定命名空间和表的存储过程对象并删除，模拟存储过程丢失的情况

    // Act // 执行阶段：调用repairTable方法修复表
    admin.repairTable(getNamespace(), getTable(), getTableMetadata(), getCreationOptions()); // 调用管理接口的repairTable方法，传入命名空间、表名、表元数据和创建选项，执行表修复操作

    // Assert // 断言阶段：验证存储过程是否被成功创建
    assertThatCode( // 使用AssertJ的断言工具验证代码执行是否抛出异常
            () -> cosmosAdminTestUtils.getTableStoredProcedure(getNamespace(), getTable()).read()) // 尝试读取存储过程，如果存储过程不存在会抛出异常
        .doesNotThrowAnyException(); // 断言没有抛出任何异常，证明存储过程已成功创建
  }
}
