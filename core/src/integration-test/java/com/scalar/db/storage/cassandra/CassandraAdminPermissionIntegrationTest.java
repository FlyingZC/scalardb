package com.scalar.db.storage.cassandra;

import static com.scalar.db.storage.cassandra.CassandraPermissionTestUtils.MAX_RETRY_COUNT;
import static com.scalar.db.storage.cassandra.CassandraPermissionTestUtils.SLEEP_BETWEEN_RETRIES_SECONDS;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.google.common.util.concurrent.Uninterruptibles;
import com.scalar.db.api.DistributedStorageAdminPermissionIntegrationTestBase;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.util.AdminTestUtils;
import com.scalar.db.util.PermissionTestUtils;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

public class CassandraAdminPermissionIntegrationTest // Cassandra存储的Admin权限集成测试类，继承自分布式存储Admin权限集成测试基类，用于验证Cassandra存储在各种权限场景下的行为
    extends DistributedStorageAdminPermissionIntegrationTestBase {
  @Override // 重写父类方法，获取测试用的Cassandra配置属性，包含连接信息和认证凭据
  protected Properties getProperties(String testName) {
    return CassandraEnv.getProperties(testName);
  }

  @Override // 重写父类方法，获取普通用户的Cassandra配置属性，用于测试权限控制场景
  protected Properties getPropertiesForNormalUser(String testName) {
    return CassandraEnv.getPropertiesForNormalUser(testName);
  }

  @Override // 重写父类方法，创建并返回Cassandra专用的Admin测试工具类实例，用于执行管理操作
  protected AdminTestUtils getAdminTestUtils(String testName) {
    return new CassandraAdminTestUtils(getProperties(testName));
  }

  @Override // 重写父类方法，创建并返回Cassandra专用的权限测试工具类实例，用于验证权限相关操作
  protected PermissionTestUtils getPermissionTestUtils(String testName) {
    return new CassandraPermissionTestUtils(getProperties(testName));
  }

  @Override // 重写父类方法，返回Cassandra表的创建选项，这里设置复制因子为1以支持单节点测试环境
  protected Map<String, String> getCreationOptions() {
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1");
  }

  @Override // 重写父类方法，等待命名空间创建完成，通过轮询机制检查命名空间是否已成功创建，因为Cassandra的元数据操作是异步的
  protected void waitForNamespaceCreation() {
    try {
      AdminTestUtils utils = getAdminTestUtils(TEST_NAME);
      int retryCount = 0;
      while (retryCount < MAX_RETRY_COUNT) {
        if (utils.namespaceExists(NAMESPACE)) {
          utils.close();
          return;
        }
        Uninterruptibles.sleepUninterruptibly(
            SLEEP_BETWEEN_RETRIES_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
        retryCount++;
      }
      utils.close();
      throw new RuntimeException("Namespace was not created after " + MAX_RETRY_COUNT + " retries");
    } catch (Exception e) {
      throw new RuntimeException("Failed to wait for namespace creation", e);
    }
  }

  @Override // 重写父类方法，等待表创建完成，通过轮询机制检查表是否已成功创建，因为Cassandra的元数据操作是异步的
  protected void waitForTableCreation() {
    try {
      AdminTestUtils utils = getAdminTestUtils(TEST_NAME);
      int retryCount = 0;
      while (retryCount < MAX_RETRY_COUNT) {
        if (utils.tableExists(NAMESPACE, TABLE)) {
          utils.close();
          return;
        }
        Uninterruptibles.sleepUninterruptibly(
            SLEEP_BETWEEN_RETRIES_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
        retryCount++;
      }
      utils.close();
      throw new RuntimeException("Table was not created after " + MAX_RETRY_COUNT + " retries");
    } catch (Exception e) {
      throw new RuntimeException("Failed to wait for table creation", e);
    }
  }

  @Override // 重写父类方法，等待命名空间删除完成，通过轮询机制检查命名空间是否已成功删除，因为Cassandra的元数据操作是异步的
  protected void waitForNamespaceDeletion() {
    try {
      AdminTestUtils utils = getAdminTestUtils(TEST_NAME);
      int retryCount = 0;
      while (retryCount < MAX_RETRY_COUNT) {
        if (!utils.namespaceExists(NAMESPACE)) {
          utils.close();
          return;
        }
        Uninterruptibles.sleepUninterruptibly(
            SLEEP_BETWEEN_RETRIES_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
        retryCount++;
      }
      utils.close();
      throw new RuntimeException("Namespace was not deleted after " + MAX_RETRY_COUNT + " retries");
    } catch (Exception e) {
      throw new RuntimeException("Failed to wait for namespace deletion", e);
    }
  }

  @Override // 重写父类方法，等待表删除完成，通过轮询机制检查表是否已成功删除，因为Cassandra的元数据操作是异步的
  protected void waitForTableDeletion() {
    try {
      AdminTestUtils utils = getAdminTestUtils(TEST_NAME);
      int retryCount = 0;
      while (retryCount < MAX_RETRY_COUNT) {
        if (!utils.tableExists(NAMESPACE, TABLE)) {
          utils.close();
          return;
        }
        Uninterruptibles.sleepUninterruptibly(
            SLEEP_BETWEEN_RETRIES_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
        retryCount++;
      }
      utils.close();
      throw new RuntimeException("Table was not deleted after " + MAX_RETRY_COUNT + " retries");
    } catch (Exception e) {
      throw new RuntimeException("Failed to wait for table deletion", e);
    }
  }

  @Test
  @Override
  @Disabled("Import-related functionality is not supported in Cassandra") // 禁用此测试，因为Cassandra不支持导入表相关的功能
  public void importTable_WithSufficientPermission_ShouldSucceed() {}

  @Test
  @Override
  public void renameColumn_WithSufficientPermission_ShouldSucceed() throws ExecutionException { // 测试在具备足够权限的情况下重命名列是否成功，针对Cassandra不支持重命名非主键列的特性
    // Arrange
    createNamespaceByRoot();
    createTableByRoot();

    // Act Assert
    // Cassandra does not support renaming non-primary key columns
    assertThatCode(() -> adminForNormalUser.renameColumn(NAMESPACE, TABLE, COL_NAME1, NEW_COL_NAME))
        .doesNotThrowAnyException();
  }

  @Test
  @Override
  @Disabled("Cassandra does not support altering column types") // 禁用此测试，因为Cassandra不支持修改列类型
  public void alterColumnType_WithSufficientPermission_ShouldSucceed() {}

  @Test
  @Override
  @Disabled("Cassandra does not support renaming tables") // 禁用此测试，因为Cassandra不支持重命名表
  public void renameTable_WithSufficientPermission_ShouldSucceed() {}
}