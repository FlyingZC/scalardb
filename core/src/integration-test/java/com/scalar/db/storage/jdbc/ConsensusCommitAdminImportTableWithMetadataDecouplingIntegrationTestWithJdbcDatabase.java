package com.scalar.db.storage.jdbc; // 定义包名，该类位于JDBC存储实现的集成测试包中

import com.scalar.db.api.DistributedStorageAdminImportTableIntegrationTestBase.TestData; // 导入测试数据类，用于定义导入表测试所需的数据结构
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类，用于管理数据库连接和配置参数
import com.scalar.db.exception.storage.ExecutionException; // 导入执行异常类，用于处理存储操作执行过程中的异常
import com.scalar.db.transaction.consensuscommit.ConsensusCommitAdminImportTableWithMetadataDecouplingIntegrationTestBase; // 导入基类，提供带元数据解耦功能的Consensus Commit导入表集成测试基础功能
import java.sql.SQLException; // 导入SQL异常类，用于处理数据库操作中的SQL相关异常
import java.util.List; // 导入List接口，用于处理测试数据列表
import java.util.Properties; // 导入Properties类，用于管理配置属性
import org.junit.jupiter.api.Test; // 导入Test注解，标记测试方法
import org.junit.jupiter.api.condition.DisabledIf; // 导入DisabledIf注解，用于根据条件禁用测试
import org.junit.jupiter.api.condition.EnabledIf; // 导入EnabledIf注解，用于根据条件启用测试
import org.slf4j.Logger; // 导入Logger接口，用于日志记录
import org.slf4j.LoggerFactory; // 导入LoggerFactory工厂类，用于创建Logger实例

@DisabledIf("com.scalar.db.storage.jdbc.JdbcEnv#isOracle") // 如果是Oracle数据库则禁用该测试类，因为Oracle可能不支持某些测试特性
public class ConsensusCommitAdminImportTableWithMetadataDecouplingIntegrationTestWithJdbcDatabase // 定义公开的集成测试类，专门测试JDBC数据库环境下带元数据解耦功能的Consensus Commit导入表功能
    extends ConsensusCommitAdminImportTableWithMetadataDecouplingIntegrationTestBase { // 继承基类，复用元数据解耦导入表测试的基础逻辑
  private static final Logger logger = // 定义静态日志记录器，用于记录测试执行过程中的信息和警告
      LoggerFactory.getLogger( // 通过LoggerFactory创建Logger实例
          ConsensusCommitAdminImportTableWithMetadataDecouplingIntegrationTestWithJdbcDatabase // 使用当前类的全限定名作为Logger名称
              .class); // 获取Class对象

  private JdbcAdminImportTestUtils testUtils; // 定义JDBC导入表测试工具类实例，用于辅助创建测试数据库和表结构

  @Override // 标注重写父类方法，提供JDBC环境特定的属性配置
  protected Properties getProps(String testName) { // 获取测试属性配置方法，参数testName用于标识测试名称
    Properties properties = JdbcEnv.getProperties(testName); // 从JdbcEnv获取基础属性配置，包含数据库连接信息

    // Set the isolation level for consistency reads for virtual tables // 设置虚拟表一致性读取的事务隔离级别
    RdbEngineStrategy rdbEngine = // 创建RDB引擎策略对象，用于根据数据库类型执行特定操作
        RdbEngineFactory.create(new JdbcConfig(new DatabaseConfig(properties))); // 通过RdbEngineFactory根据配置创建对应的数据库引擎策略
    properties.setProperty( // 设置属性值到properties对象中
        JdbcConfig.ISOLATION_LEVEL, // 设置隔离级别配置项
        JdbcTestUtils.getIsolationLevel( // 获取适合当前数据库引擎的隔离级别
                rdbEngine.getMinimumIsolationLevelForConsistentVirtualTableRead()) // 获取虚拟表一致性读取所需的最小隔离级别
            .name()); // 将隔离级别枚举转换为字符串名称

    testUtils = new JdbcAdminImportTestUtils(properties); // 初始化JDBC导入表测试工具，传入配置属性
    return properties; // 返回配置好的属性对象
  }

  @Override // 标注重写父类方法，提供测试后的清理逻辑
  public void afterAll() { // 所有测试执行后的清理方法
    try { // 尝试执行清理操作
      super.afterAll(); // 调用父类的afterAll方法，执行基类的清理逻辑
    } catch (Exception e) { // 捕获清理过程中可能出现的异常
      logger.warn("Failed to call super.afterAll", e); // 记录警告日志，提示父类清理失败
    }

    try { // 尝试关闭测试工具
      if (testUtils != null) { // 检查testUtils是否已初始化
        testUtils.close(); // 关闭测试工具，释放数据库连接等资源
      }
    } catch (Exception e) { // 捕获关闭过程中可能出现的异常
      logger.warn("Failed to close test utils", e); // 记录警告日志，提示测试工具关闭失败
    }
  }

  @Override // 标注重写父类方法，创建包含所有数据类型的现有数据库
  protected List<TestData> createExistingDatabaseWithAllDataTypes() throws SQLException { // 创建包含所有数据类型的测试数据库方法，可能抛出SQL异常
    return testUtils.createExistingDatabaseWithAllDataTypes(namespace); // 调用测试工具创建包含所有数据类型的数据库，使用当前命名空间
  }

  @Override // 标注重写父类方法，删除不可导入的表
  protected void dropNonImportableTable(String table) throws SQLException { // 删除不可导入表的方法，参数table为表名，可能抛出SQL异常
    testUtils.dropTable(namespace, table); // 调用测试工具删除指定命名空间下的表
  }

  @SuppressWarnings("unused") // 抑制未使用警告，因为该方法可能被条件注解引用
  private boolean isSqlite() { // 判断当前数据库是否为SQLite的私有方法
    return JdbcEnv.isSqlite(); // 调用JdbcEnv的静态方法判断是否为SQLite数据库
  }

  @Test // 标注为测试方法
  @Override // 标注重写父类测试方法
  @DisabledIf("isSqlite") // 如果是SQLite数据库则禁用该测试
  public void importTable_ShouldWorkProperly() throws Exception { // 测试导入表功能正常工作的方法，可能抛出异常
    super.importTable_ShouldWorkProperly(); // 调用父类的导入表测试方法，验证导入表功能
  }

  @Test // 标注为测试方法
  @Override // 标注重写父类测试方法
  @EnabledIf("isSqlite") // 仅在SQLite数据库环境下启用该测试
  public void importTable_ForUnsupportedDatabase_ShouldThrowUnsupportedOperationException() // 测试在不支持的数据库上导入表应抛出不支持操作异常的方法
      throws ExecutionException { // 可能抛出执行异常
    super.importTable_ForUnsupportedDatabase_ShouldThrowUnsupportedOperationException(); // 调用父类方法，验证在不支持的数据库上导入表时抛出正确的异常
  }
}