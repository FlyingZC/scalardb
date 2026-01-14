package com.scalar.db.storage.cosmos; // 包声明，定义该测试类所在的包路径

import static org.assertj.core.api.Assertions.assertThatCode; // 静态导入AssertJ的断言工具类，用于验证代码执行不抛出异常

import com.scalar.db.exception.storage.ExecutionException; // 导入ScalarDB存储执行异常类，用于处理存储操作中的异常情况
import com.scalar.db.transaction.consensuscommit.ConsensusCommitAdminRepairIntegrationTestBase; // 导入共识提交管理修复集成测试基类，提供测试框架和通用测试方法
import java.util.Map; // 导入Java集合框架的Map接口，用于存储键值对
import java.util.Properties; // 导入Java属性类，用于加载和存储配置属性
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，标记测试方法

public class ConsensusCommitAdminRepairIntegrationTestWithCosmos // 测试类：针对Cosmos数据库的共识提交管理修复集成测试，继承自基类以复用测试逻辑
    extends ConsensusCommitAdminRepairIntegrationTestBase { // 继承共识提交管理修复集成测试基类，获得通用的测试方法和工具

  @Override // 重写父类方法，提供Cosmos特定的属性配置
  protected Properties getProps(String testName) { // 获取测试属性配置方法，参数为测试名称，返回配置属性对象
    return CosmosEnv.getProperties(testName); // 调用Cosmos环境工具类获取指定测试名称的配置属性
  }

  @Override // 重写父类方法，提供Cosmos特定的创建选项
  protected Map<String, String> getCreationOptions() { // 获取表创建选项方法，返回包含创建配置的键值对映射
    return CosmosEnv.getCreationOptions(); // 调用Cosmos环境工具类获取默认的表创建选项配置
  }

  @Override // 重写父类方法，初始化Cosmos特定的测试环境
  protected void initialize(String testName) throws Exception { // 初始化测试环境方法，参数为测试名称，可能抛出异常
    super.initialize(testName); // 调用父类初始化方法，执行通用的初始化逻辑
    adminTestUtils = new CosmosAdminTestUtils(getProperties(testName)); // 创建Cosmos管理测试工具实例，用于Cosmos特定的管理操作
  }

  @Test // 标记为测试方法，JUnit 5会自动执行此方法
  public void repairTable_ForTableWithoutStoredProcedure_ShouldCreateStoredProcedure() // 测试方法：验证当表没有存储过程时，修复操作应该创建存储过程
      throws ExecutionException { // 方法声明可能抛出存储执行异常
    // Arrange // 准备阶段：设置测试前置条件
    CosmosAdminTestUtils cosmosAdminTestUtils = (CosmosAdminTestUtils) adminTestUtils; // 将父类管理测试工具转换为Cosmos特定的管理测试工具类型
    cosmosAdminTestUtils.getTableStoredProcedure(getNamespace(), getTable()).delete(); // 获取指定命名空间和表的存储过程并删除，模拟表没有存储过程的情况

    // Act // 执行阶段：调用被测试的方法
    admin.repairTable(getNamespace(), getTable(), getTableMetadata(), getCreationOptions()); // 调用管理器的修复表方法，传入命名空间、表名、表元数据和创建选项，触发存储过程创建逻辑

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThatCode( // 使用AssertJ验证代码执行不抛出异常
            () -> cosmosAdminTestUtils.getTableStoredProcedure(getNamespace(), getTable()).read()) // Lambda表达式：读取指定命名空间和表的存储过程，验证存储过程是否成功创建
        .doesNotThrowAnyException(); // 断言读取操作不抛出任何异常，证明存储过程已成功创建
  }
} // 类结束大括号
