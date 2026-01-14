package com.scalar.db.storage.cassandra;

import com.datastax.driver.core.Session;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.util.PermissionTestUtils;
import java.util.Properties;

public class CassandraPermissionTestUtils implements PermissionTestUtils { // Cassandra权限测试工具类，实现了PermissionTestUtils接口，用于在集成测试中管理Cassandra数据库的用户权限创建、删除和授权操作
  public static final int SLEEP_BETWEEN_RETRIES_SECONDS = 3; // 重试之间的休眠时间（秒），用于在权限操作失败时等待后重试
  public static final int MAX_RETRY_COUNT = 10; // 最大重试次数，限制权限操作的重试次数以避免无限循环

  private final ClusterManager clusterManager; // Cassandra集群管理器，用于管理Cassandra连接和会话，是执行权限操作的核心组件

  public CassandraPermissionTestUtils(Properties properties) { // 构造函数，接收配置属性并初始化集群管理器，用于后续的权限操作
    DatabaseConfig databaseConfig = new DatabaseConfig(properties); // 从属性配置创建数据库配置对象，封装连接Cassandra所需的配置信息
    clusterManager = new ClusterManager(databaseConfig); // 使用数据库配置创建集群管理器实例，建立与Cassandra集群的连接
  }

  @Override
  public void createNormalUser(String userName, String password) { // 创建普通用户方法，在Cassandra中创建具有登录权限的角色，用于测试权限控制
    clusterManager
        .getSession()
        .execute(
            String.format(
                "CREATE ROLE %s WITH PASSWORD = '%s' AND LOGIN = true", userName, password)); // 执行CQL语句创建角色，设置密码并启用登录权限，使其成为可登录的普通用户
  }

  @Override
  public void dropNormalUser(String userName) { // 删除普通用户方法，从Cassandra中移除指定的角色，用于测试清理
    clusterManager.getSession().execute(String.format("DROP ROLE %s", userName)); // 执行CQL语句删除角色，清理测试创建的用户
  }

  @Override
  public void grantRequiredPermission(String userName) { // 授予所需权限方法，为指定用户授予在所有Keyspace上的必要权限，使其能够执行数据库操作
    Session session = clusterManager.getSession(); // 获取Cassandra会话对象，用于执行授权语句
    for (String grantStatement : getGrantPermissionStatements(userName)) { // 遍历所有需要授予的权限语句，逐一执行授权
      session.execute(grantStatement); // 执行单条授权语句，将特定权限授予用户
    }
  }

  private String[] getGrantPermissionStatements(String userName) { // 获取授权语句数组方法，生成授予用户所有必要权限的CQL语句数组
    return new String[] {
      String.format("GRANT CREATE ON ALL KEYSPACES TO %s", userName), // 授予创建权限，允许用户在所有Keyspace中创建表、索引等对象
      String.format("GRANT DROP ON ALL KEYSPACES TO %s", userName), // 授予删除权限，允许用户在所有Keyspace中删除表、索引等对象
      String.format("GRANT ALTER ON ALL KEYSPACES TO %s", userName), // 授予修改权限，允许用户在所有Keyspace中修改表结构
      String.format("GRANT SELECT ON ALL KEYSPACES TO %s", userName), // 授予查询权限，允许用户在所有Keyspace中执行SELECT查询操作
      String.format("GRANT MODIFY ON ALL KEYSPACES TO %s", userName) // 授予修改数据权限，允许用户在所有Keyspace中执行INSERT、UPDATE、DELETE等数据修改操作
    };
  }

  @Override
  public void close() { // 关闭方法，释放集群管理器占用的资源，关闭与Cassandra的连接
    clusterManager.close(); // 关闭集群管理器，释放连接和会话资源
  }
}
