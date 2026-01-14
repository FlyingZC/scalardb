package com.scalar.db.storage.objectstorage; // 定义ObjectStorage存储引擎的跨分区扫描集成测试类所在的包

import com.scalar.db.api.DistributedStorageCrossPartitionScanIntegrationTestBase; // 导入分布式存储跨分区扫描集成测试的基类，提供通用的测试用例模板
import java.util.Properties; // 导入Properties类，用于存储配置属性
import org.junit.jupiter.api.Disabled; // 导入Disabled注解，用于标记禁用的测试方法
import org.junit.jupiter.api.Test; // 导入Test注解，用于标记测试方法

public class ObjectStorageCrossPartitionScanIntegrationTest // ObjectStorage跨分区扫描集成测试类，用于验证ObjectStorage存储引擎在跨分区扫描场景下的功能正确性和性能表现，继承自通用测试基类以复用测试逻辑
    extends DistributedStorageCrossPartitionScanIntegrationTestBase { // 继承分布式存储跨分区扫描集成测试基类，获得通用的跨分区扫描测试能力

  @Override // 重写基类方法，提供ObjectStorage特定的属性配置
  protected Properties getProperties(String testName) { // 获取测试所需的配置属性，参数testName为测试名称用于标识不同的测试场景
    return ObjectStorageEnv.getProperties(testName); // 调用ObjectStorageEnv工具类获取ObjectStorage环境特定的配置属性，包括连接信息、认证凭证等
  }

  @Override // 重写基类方法，指定测试使用的线程数
  protected int getThreadNum() { // 获取并发测试时使用的线程数量，用于模拟并发场景下的跨分区扫描操作
    return 3; // 返回固定值3，表示测试时使用3个线程并发执行，可根据ObjectStorage的实际性能特点调整
  }

  @Override // 重写基类方法，指示是否支持并行DDL操作
  protected boolean isParallelDdlSupported() { // 判断ObjectStorage存储引擎是否支持并行的数据定义语言操作，如表创建、索引创建等
    return false; // 返回false表示ObjectStorage不支持并行DDL操作，测试框架将据此调整测试策略避免并发DDL冲突
  }

  @Test // 标记为测试方法，JUnit测试框架会自动执行此方法
  @Override // 重写基类中的测试方法，针对ObjectStorage存储引擎进行特定配置
  @Disabled("Cross-partition scan with ordering is not supported in Object Storage") // 禁用此测试方法，原因是Object Storage不支持带排序的跨分区扫描操作
  public void scan_WithOrderingForNonPrimaryColumns_ShouldReturnProperResult() {} // 测试对非主键列进行排序的跨分区扫描操作是否能返回正确结果，方法体为空因为测试被禁用
}