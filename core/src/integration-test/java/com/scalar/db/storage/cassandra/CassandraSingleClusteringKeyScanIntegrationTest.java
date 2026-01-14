package com.scalar.db.storage.cassandra; // 指定该类所在的包路径，属于Cassandra存储实现的集成测试包

import com.scalar.db.api.DistributedStorageSingleClusteringKeyScanIntegrationTestBase; // 导入单聚簇键扫描集成测试的基类，提供通用的测试框架
import com.scalar.db.io.DataType; // 导入数据类型枚举，用于定义列的数据类型
import java.util.Collections; // 导入Java集合工具类，用于创建不可修改的单元素集合
import java.util.List; // 导入List接口，用于存储有序的数据类型集合
import java.util.Map; // 导入Map接口，用于存储键值对形式的创建选项
import java.util.Properties; // 导入Properties类，用于配置数据库连接属性
import java.util.stream.Collectors; // 导入流收集器，用于对流操作结果进行收集转换

public class CassandraSingleClusteringKeyScanIntegrationTest // 单聚簇键扫描集成测试类，专门用于验证Cassandra存储在单聚簇键场景下的扫描功能正确性，继承自通用测试基类以复用测试逻辑
    extends DistributedStorageSingleClusteringKeyScanIntegrationTestBase { // 继承分布式存储单聚簇键扫描集成测试基类，复用其提供的测试方法和基础设置
  @Override // 重写父类方法，提供Cassandra特定的配置属性
  protected Properties getProperties(String testName) { // 根据测试名称获取Cassandra环境的配置属性，用于建立与Cassandra数据库的连接
    return CassandraEnv.getProperties(testName); // 调用CassandraEnv工具类的静态方法获取测试环境配置，包含连接地址、端口、用户名、密码等信息
  } // 方法结束

  @Override // 重写父类方法，提供Cassandra特定的创建选项
  protected Map<String, String> getCreationOptions() { // 获取创建表的选项配置，主要用于设置Cassandra的复制因子等参数
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 创建一个不可修改的单元素Map，设置Cassandra的复制因子为1，即数据只在一个节点上存储，用于测试环境
  } // 方法结束

  @Override // 重写父类方法，过滤掉Cassandra不支持的数据类型
  protected List<DataType> getClusteringKeyTypes() { // 获取聚簇键的数据类型列表，过滤掉Cassandra不支持的数据类型以确保测试能够正常运行
    return super.getClusteringKeyTypes().stream() // 调用父类方法获取默认的聚簇键类型列表，并将其转换为流以便进行过滤操作
        .filter(type -> type != DataType.TIMESTAMP) // 过滤掉TIMESTAMP数据类型，因为Cassandra在聚簇键中使用TIMESTAMP可能存在兼容性问题或特殊限制
        .collect(Collectors.toList()); // 将过滤后的流收集为List对象返回，作为Cassandra支持的聚簇键数据类型列表
  } // 方法结束
} // 类结束