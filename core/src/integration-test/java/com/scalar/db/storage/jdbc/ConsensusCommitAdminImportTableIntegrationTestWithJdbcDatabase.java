package com.scalar.db.storage.jdbc; // 定义包名，该类属于JDBC存储模块的集成测试包

import com.scalar.db.api.DistributedStorageAdminImportTableIntegrationTestBase.TestData; // 导入测试数据类型，用于描述导入表测试所需的测试数据结构
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类，用于处理存储操作过程中的异常
import com.scalar.db.transaction.consensuscommit.ConsensusCommitAdminImportTableIntegrationTestBase; // 导入共识提交管理器导入表集成测试基类，提供导入表测试的基础框架
import java.sql.SQLException; // 导入SQL异常类，用于处理数据库操作过程中的SQL相关异常
import java.util.List; // 导入List接口，用于存储测试数据列表
import java.util.Properties; // 导入Properties类，用于配置数据库连接属性
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法
import org.junit.jupiter.api.condition.DisabledIf; // 导入条件禁用测试注解，根据条件禁用特定测试
import org.junit.jupiter.api.condition.EnabledIf; // 导入条件启用测试注解，根据条件启用特定测试
import org.slf4j.Logger; // 导入SLF4J日志接口，用于记录测试过程中的日志信息
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂类，用于创建Logger实例

public class ConsensusCommitAdminImportTableIntegrationTestWithJdbcDatabase // 定义JDBC数据库的共识提交管理器导入表集成测试类，用于测试在JDBC数据库环境下导入表功能的正确性
    extends ConsensusCommitAdminImportTableIntegrationTestBase { // 继承共识提交管理器导入表集成测试基类，复用基础的测试逻辑和方法
  private static final Logger logger = // 声明静态日志记录器，用于记录测试执行过程中的日志信息
      LoggerFactory.getLogger(ConsensusCommitAdminImportTableIntegrationTestWithJdbcDatabase.class); // 通过日志工厂获取当前类的Logger实例

  private JdbcAdminImportTestUtils testUtils; // 声明JDBC管理器导入测试工具类实例，用于辅助执行数据库导入表相关的测试操作

  @Override // 重写父类方法，提供JDBC环境特定的属性配置
  protected Properties getProps(String testName) { // 获取数据库连接属性方法，根据测试名称返回对应的配置属性
    Properties properties = JdbcEnv.getProperties(testName); // 从JDBC环境配置中获取指定测试名称的属性对象
    testUtils = new JdbcAdminImportTestUtils(properties); // 使用获取的属性初始化JDBC导入测试工具类实例
    return JdbcEnv.getProperties(testName); // 再次获取并返回JDBC环境属性，确保测试使用正确的配置
  }

  @Override // 重写父类方法，提供JDBC环境特定的清理逻辑
  public void afterAll() { // 所有测试执行后的清理方法，用于释放测试资源
    try { // 开始异常捕获块，处理父类清理过程中可能出现的异常
      super.afterAll(); // 调用父类的afterAll方法，执行基类的清理逻辑
    } catch (Exception e) { // 捕获所有异常，防止清理过程影响测试结果
      logger.warn("Failed to call super.afterAll", e); // 记录警告日志，提示父类清理方法执行失败
    }

    try { // 开始异常捕获块，处理测试工具关闭过程中可能出现的异常
      if (testUtils != null) { // 检查测试工具实例是否已初始化
        testUtils.close(); // 关闭测试工具，释放数据库连接等资源
      }
    } catch (Exception e) { // 捕获所有异常，防止关闭过程影响测试结果
      logger.warn("Failed to close test utils", e); // 记录警告日志，提示测试工具关闭失败
    }
  }

  @Override // 重写父类方法，提供JDBC环境特定的数据库创建逻辑
  protected List<TestData> createExistingDatabaseWithAllDataTypes() throws SQLException { // 创建包含所有数据类型的现有数据库方法，用于准备导入表测试所需的数据环境
    return testUtils.createExistingDatabaseWithAllDataTypes(namespace); // 调用测试工具创建包含所有数据类型的数据库表，返回测试数据列表
  }

  @Override // 重写父类方法，提供JDBC环境特定的表删除逻辑
  protected void dropNonImportableTable(String table) throws SQLException { // 删除不可导入表方法，用于清理测试过程中创建的临时表
    testUtils.dropTable(namespace, table); // 调用测试工具删除指定命名空间下的表
  }

  @SuppressWarnings("unused") // 抑制未使用警告，该方法被条件注解使用，不会被直接调用
  private boolean isSqlite() { // 判断当前数据库是否为SQLite的私有方法，用于条件控制测试执行
    return JdbcEnv.isSqlite(); // 调用JDBC环境判断方法，返回当前是否使用SQLite数据库
  }

  @Test // 标记为测试方法，JUnit5会自动执行此方法
  @Override // 重写父类测试方法，提供JDBC环境特定的导入表测试
  @DisabledIf("isSqlite") // 当数据库为SQLite时禁用此测试，因为SQLite不支持导入表功能
  public void importTable_ShouldWorkProperly() throws Exception { // 导入表功能正常工作的测试方法，验证在支持的数据库中导入表操作的正确性
    super.importTable_ShouldWorkProperly(); // 调用父类的导入表测试方法，执行核心测试逻辑
  }

  @Test // 标记为测试方法，JUnit5会自动执行此方法
  @Override // 重写父类测试方法，提供JDBC环境特定的异常处理测试
  @EnabledIf("isSqlite") // 当数据库为SQLite时启用此测试，专门测试不支持导入表功能的异常情况
  public void importTable_ForUnsupportedDatabase_ShouldThrowUnsupportedOperationException() // 在不支持的数据库中导入表应抛出不支持操作异常的测试方法，验证异常处理逻辑
      throws ExecutionException { // 声明可能抛出存储执行异常
    super.importTable_ForUnsupportedDatabase_ShouldThrowUnsupportedOperationException(); // 调用父类的异常测试方法，执行核心异常验证逻辑
  }
} // 类定义结束，该类专门用于测试JDBC数据库环境下的共识提交管理器导入表功能
