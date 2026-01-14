package com.scalar.db.storage.cassandra; // Cassandra存储实现的测试包，包含针对Cassandra特定功能的集成测试

import com.scalar.db.api.DistributedStorageMultipleClusteringKeyScanIntegrationTestBase; // 导入分布式存储多聚簇键扫描集成测试的基类，提供测试框架和通用测试方法
import com.scalar.db.io.DataType; // 导入ScalarDB的数据类型枚举，定义支持的数据类型如INT、BIGINT、TEXT等
import java.util.Collections; // 导入Java集合工具类，用于创建不可修改的单元素集合
import java.util.List; // 导入Java列表接口，用于存储有序的数据类型集合
import java.util.Map; // 导入Java映射接口，用于存储键值对形式的创建选项
import java.util.Properties; // 导入Java属性类，用于存储配置信息如连接参数、测试名称等
import java.util.stream.Collectors; // 导入Java流收集器，用于将流转换为集合

public class CassandraMultipleClusteringKeyScanIntegrationTest // Cassandra多聚簇键扫描集成测试类，继承自通用测试基类，专门测试Cassandra在多聚簇键场景下的扫描功能，验证分页、范围查询等特性
    extends DistributedStorageMultipleClusteringKeyScanIntegrationTestBase { // 继承分布式存储多聚簇键扫描集成测试基类，复用通用测试逻辑和断言方法

  @Override // 重写基类方法，提供Cassandra特定的测试属性配置
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，接收测试名称作为参数，返回包含Cassandra连接配置的Properties对象
    return CassandraEnv.getProperties(testName); // 调用CassandraEnv工具类获取测试属性，根据测试名称返回对应的配置，包含contact_points、username、password等连接信息
  } // 方法结束，返回测试所需的Cassandra配置属性

  @Override // 重写基类方法，提供Cassandra特定的表创建选项
  protected Map<String, String> getCreationOptions() { // 获取表创建选项方法，返回包含Cassandra特定配置的映射，用于控制表的物理存储和复制策略
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 创建只包含复制因子的单元素映射，设置Cassandra的复制因子为1，表示数据只存储在一个节点上，适用于单节点测试环境
  } // 方法结束，返回Cassandra表创建所需的配置选项

  @Override // 重写基类方法，过滤Cassandra不支持的数据类型
  protected List<DataType> getDataTypes() { // 获取测试数据类型列表方法，返回经过过滤的数据类型集合，排除Cassandra不支持或处理有问题的类型
    return super.getDataTypes().stream() // 调用父类获取所有支持的数据类型列表并转换为流，以便进行过滤操作
        .filter(type -> type != DataType.TIMESTAMP) // 过滤掉TIMESTAMP时间戳类型，因为Cassandra对TIMESTAMP类型的处理可能存在兼容性问题或测试不稳定
        .collect(Collectors.toList()); // 将过滤后的流收集为List列表，返回给测试框架使用
  } // 方法结束，返回过滤后的数据类型列表，确保测试只使用Cassandra完全支持的数据类型
} // 类定义结束，这是Cassandra多聚簇键扫描集成测试类的完整实现
