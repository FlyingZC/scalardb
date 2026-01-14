package com.scalar.db.storage.jdbc; // 定义JDBC存储相关的包路径

import static com.scalar.db.storage.jdbc.JdbcPermissionTestUtils.DDL_WAIT_SECONDS; // 静态导入JDBC权限测试工具类中的DDL等待秒数常量

import com.google.common.util.concurrent.Uninterruptibles; // 导入Google Guava提供的不中断休眠工具类
import com.scalar.db.api.DistributedStorageAdminPermissionIntegrationTestBase; // 导入分布式存储管理员权限集成测试基类
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类
import com.scalar.db.util.AdminTestUtils; // 导入管理员测试工具类
import com.scalar.db.util.PermissionTestUtils; // 导入权限测试工具类
import java.util.Properties; // 导入Java属性类
import java.util.concurrent.TimeUnit; // 导入时间单位枚举类
import org.junit.jupiter.api.Test; // 导入JUnit5测试注解
import org.junit.jupiter.api.condition.DisabledIf; // 导入JUnit5条件禁用测试注解

public class JdbcAdminPermissionIntegrationTest // JDBC管理员权限集成测试类，用于验证JDBC存储的各种权限管理场景
    extends DistributedStorageAdminPermissionIntegrationTestBase { // 继承分布式存储管理员权限集成测试基类，复用通用测试逻辑
  private RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略对象，用于根据不同数据库类型执行特定操作

  @Override // 重写父类方法
  protected Properties getProperties(String testName) { // 获取测试配置属性方法，testName参数用于区分不同测试场景的配置
    Properties properties = JdbcEnv.getProperties(testName); // 从JDBC环境获取测试属性配置
    rdbEngine = RdbEngineFactory.create(new JdbcConfig(new DatabaseConfig(properties))); // 根据配置创建对应的关系型数据库引擎策略实例
    return properties; // 返回获取到的属性配置
  }

  @Override // 重写父类方法
  protected Properties getPropertiesForNormalUser(String testName) { // 获取普通用户配置属性方法，用于测试权限限制场景
    return JdbcEnv.getPropertiesForNormalUser(testName); // 从JDBC环境获取普通用户的属性配置
  }

  @Override // 重写父类方法
  protected AdminTestUtils getAdminTestUtils(String testName) { // 获取管理员测试工具方法，提供管理员级别的测试辅助功能
    return new JdbcAdminTestUtils(getProperties(testName)); // 创建并返回JDBC管理员测试工具实例，传入测试属性配置
  }

  @Override // 重写父类方法
  protected PermissionTestUtils getPermissionTestUtils(String testName) { // 获取权限测试工具方法，提供权限验证相关的测试辅助功能
    return new JdbcPermissionTestUtils(getProperties(testName)); // 创建并返回JDBC权限测试工具实例，传入测试属性配置
  }

  @Override // 重写父类方法
  protected void waitForTableCreation() { // 等待表创建完成方法，确保DDL操作执行完毕后继续测试
    waitForDdlCompletion(); // 调用等待DDL完成方法，确保表创建操作已完全生效
  }

  @Override // 重写父类方法
  protected void waitForNamespaceCreation() { // 等待命名空间创建完成方法，确保DDL操作执行完毕后继续测试
    waitForDdlCompletion(); // 调用等待DDL完成方法，确保命名空间创建操作已完全生效
  }

  @Override // 重写父类方法
  protected void waitForTableDeletion() { // 等待表删除完成方法，确保DDL操作执行完毕后继续测试
    waitForDdlCompletion(); // 调用等待DDL完成方法，确保表删除操作已完全生效
  }

  @Override // 重写父类方法
  protected void waitForNamespaceDeletion() { // 等待命名空间删除完成方法，确保DDL操作执行完毕后继续测试
    waitForDdlCompletion(); // 调用等待DDL完成方法，确保命名空间删除操作已完全生效
  }

  @Override // 重写父类方法
  protected void sleepBetweenTests() { // 测试之间休眠方法，确保前一个测试的DDL操作完全完成后再执行下一个测试
    // Sleep to ensure the DDL operations executed as ACT are completed before the next setup. // 休眠以确保作为ACT执行的DDL操作在下一个设置之前完成
    waitForDdlCompletion(); // 调用等待DDL完成方法，确保所有DDL操作已完全生效
  }

  private void waitForDdlCompletion() { // 等待DDL操作完成的私有方法，避免数据库版本不匹配错误
    if (JdbcTestUtils.isYugabyte(rdbEngine)) { // 判断当前数据库引擎是否为YugabyteDB
      // This is needed to avoid schema or catalog version mismatch database errors. // 这是为了避免模式或目录版本不匹配的数据库错误
      Uninterruptibles.sleepUninterruptibly(DDL_WAIT_SECONDS, TimeUnit.SECONDS); // 不可中断地休眠指定的秒数，等待DDL操作完成
    }
  }

  @SuppressWarnings("unused") // 抑制未使用警告注解，该方法可能被条件注解使用
  private boolean isSqlite() { // 判断是否为SQLite数据库的私有方法
    return JdbcEnv.isSqlite(); // 调用JDBC环境工具类的静态方法判断当前是否使用SQLite
  }

  @Test // 标注为JUnit测试方法
  @Override // 重写父类方法
  @DisabledIf("isSqlite") // 如果是SQLite数据库则禁用此测试，因为SQLite可能不支持该功能
  public void alterColumnType_WithSufficientPermission_ShouldSucceed() throws ExecutionException { // 测试在拥有足够权限时修改列类型应该成功的方法
    super.alterColumnType_WithSufficientPermission_ShouldSucceed(); // 调用父类的测试方法执行实际的测试逻辑
  }
}