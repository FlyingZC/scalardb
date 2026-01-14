package com.scalar.db.storage.cassandra; // Cassandra存储相关的包声明，包含Cassandra存储实现和集成测试类

import com.scalar.db.api.DistributedStorageAdminRepairIntegrationTestBase; // 导入分布式存储管理器修复功能的集成测试基类，提供了修复功能的测试框架
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类，用于管理数据库连接和配置信息
import java.util.Collections; // 导入Java集合工具类，提供不可修改集合的创建方法
import java.util.Map; // 导入Map接口，用于存储键值对映射关系
import java.util.Properties; // 导入Properties类，用于管理配置属性

public class CassandraAdminRepairIntegrationTest // Cassandra管理器修复功能的集成测试类，继承自分布式存储管理器修复集成测试基类，专门用于测试Cassandra存储的修复功能
    extends DistributedStorageAdminRepairIntegrationTestBase { // 继承分布式存储管理器修复集成测试基类，复用其测试框架和通用测试方法

  @Override // 重写父类方法，提供Cassandra特定的属性配置实现
  protected Properties getProperties(String testName) { // 获取测试用的数据库属性配置，参数testName为测试名称，用于区分不同测试的配置
    return CassandraEnv.getProperties(testName); // 调用Cassandra环境工具类获取测试属性配置，返回包含连接信息等配置的Properties对象
  } // 方法结束，返回测试所需的配置属性

  @Override // 重写父类方法，提供Cassandra特定的创建选项配置
  protected Map<String, String> getCreationOptions() { // 获取创建表或命名空间时的选项配置，返回键值对映射
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 返回包含复制因子的配置，设置为1表示单副本，适用于测试环境
  } // 方法结束，返回创建选项映射

  @Override // 重写父类方法，初始化Cassandra管理器和测试工具
  protected void initialize(String testName) { // 初始化测试环境，参数testName为测试名称，用于获取对应的配置
    Properties properties = getProperties(testName); // 根据测试名称获取数据库属性配置
    ClusterManager clusterManager = new ClusterManager(new DatabaseConfig(properties)); // 创建集群管理器，使用数据库配置初始化，负责管理Cassandra集群连接
    // Share the ClusterManager so that the keyspace metadata stay consistent between the Admin and // 共享ClusterManager以确保Admin和AdminTestUtils之间的keyspace元数据保持一致
    // AdminTestUtils // 避免因使用不同的集群管理器实例导致元数据不一致的问题
    admin = new CassandraAdmin(clusterManager, new DatabaseConfig(properties)); // 创建Cassandra管理器实例，使用共享的集群管理器和数据库配置，用于执行管理操作
    adminTestUtils = new CassandraAdminTestUtils(properties, clusterManager); // 创建Cassandra管理器测试工具实例，使用相同的配置和集群管理器，用于测试辅助功能
  } // 方法结束，完成管理器和测试工具的初始化

  @Override // 重写父类方法，提供Cassandra对时间戳类型的支持情况
  protected boolean isTimestampTypeSupported() { // 检查是否支持时间戳类型，用于确定测试中是否需要跳过时间戳相关测试
    return false; // 返回false表示Cassandra不支持时间戳类型，测试框架将跳过相关测试用例
  } // 方法结束，返回不支持时间戳类型的标志
} // 类结束，Cassandra管理器修复功能集成测试类定义完成
