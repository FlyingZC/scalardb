package com.scalar.db.storage.cassandra;

import static com.scalar.db.storage.cassandra.CassandraPermissionTestUtils.MAX_RETRY_COUNT;
import static com.scalar.db.storage.cassandra.CassandraPermissionTestUtils.SLEEP_BETWEEN_RETRIES_SECONDS;

import com.google.common.util.concurrent.Uninterruptibles;
import com.scalar.db.api.DistributedStoragePermissionIntegrationTestBase;
import com.scalar.db.util.AdminTestUtils;
import com.scalar.db.util.PermissionTestUtils;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

public class CassandraPermissionIntegrationTest // Cassandra权限集成测试类，用于验证Cassandra存储的权限控制功能，继承自分布式存储权限集成测试基类
    extends DistributedStoragePermissionIntegrationTestBase {
  @Override
  protected Properties getProperties(String testName) { // 获取测试配置属性，用于连接Cassandra集群
    return CassandraEnv.getProperties(testName); // 调用Cassandra环境工具类获取指定测试名称的配置属性
  }

  @Override
  protected Properties getPropertiesForNormalUser(String testName) { // 获取普通用户的测试配置属性
    return CassandraEnv.getPropertiesForNormalUser(testName); // 调用Cassandra环境工具类获取普通用户的配置属性
  }

  @Override
  protected PermissionTestUtils getPermissionTestUtils(String testName) { // 获取权限测试工具类实例
    return new CassandraPermissionTestUtils(getProperties(testName)); // 创建Cassandra权限测试工具实例，传入测试属性配置
  }

  @Override
  protected AdminTestUtils getAdminTestUtils(String testName) { // 获取管理工具类实例
    return new CassandraAdminTestUtils(getProperties(testName)); // 创建Cassandra管理工具实例，传入测试属性配置
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 获取表创建选项配置
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 返回包含复制因子为1的配置映射，用于单节点测试环境
  }

  @Override
  protected void waitForDdlCompletion() { // 等待DDL操作完成，确保表创建成功
    try {
      AdminTestUtils utils = getAdminTestUtils(TEST_NAME); // 获取管理工具实例用于检查表状态
      int retryCount = 0; // 初始化重试计数器
      while (retryCount < MAX_RETRY_COUNT) { // 在最大重试次数内循环检查表是否创建成功
        if (utils.tableExists(NAMESPACE, TABLE)) { // 检查指定命名空间和表名的表是否存在
          utils.close(); // 关闭管理工具资源
          return; // 表已创建，退出等待
        }
        Uninterruptibles.sleepUninterruptibly(SLEEP_BETWEEN_RETRIES_SECONDS, TimeUnit.SECONDS); // 不可中断地休眠指定秒数
        retryCount++; // 增加重试计数器
      }
      utils.close(); // 关闭管理工具资源
      throw new RuntimeException("Table was not created after " + MAX_RETRY_COUNT + " retries"); // 达到最大重试次数后抛出运行时异常
    } catch (Exception e) { // 捕获异常
      throw new RuntimeException("Failed to wait for table creation", e); // 抛出运行时异常，包装原始异常信息
    }
  }
}
