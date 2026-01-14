package com.scalar.db.storage.cassandra; // 声明包名，位于com.scalar.db.storage.cassandra包下，这是Cassandra存储实现的集成测试包

import com.scalar.db.api.DistributedStorageSinglePartitionKeyIntegrationTestBase; // 导入分布式存储单分区键集成测试基类，提供通用的单分区键测试框架
import com.scalar.db.io.DataType; // 导入数据类型枚举，用于定义列的数据类型
import java.util.Collections; // 导入Java集合工具类，用于创建不可修改的单元素集合
import java.util.List; // 导入List接口，用于存储有序的元素集合
import java.util.Map; // 导入Map接口，用于存储键值对映射
import java.util.Properties; // 导入Properties类，用于存储配置属性
import java.util.stream.Collectors; // 导入流收集器，用于将流转换为集合

public class CassandraSinglePartitionKeyIntegrationTest // Cassandra单分区键集成测试类，用于验证Cassandra存储在单分区键场景下的功能正确性
    extends DistributedStorageSinglePartitionKeyIntegrationTestBase { // 继承分布式存储单分区键集成测试基类，复用通用的测试逻辑
  @Override // 重写父类方法，提供Cassandra特定的属性配置
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，参数testName为测试名称，返回配置属性对象
    return CassandraEnv.getProperties(testName); // 调用CassandraEnv工具类获取Cassandra环境的属性配置，包括连接信息等
  } // 方法结束

  @Override // 重写父类方法，提供Cassandra特定的表创建选项
  protected Map<String, String> getCreationOptions() { // 获取表创建选项方法，返回键值对映射，用于配置表的创建参数
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 创建单元素映射，设置Cassandra的复制因子为1，确保测试环境的数据副本数为1
  } // 方法结束

  @Override // 重写父类方法，过滤掉Cassandra不支持或需要特殊处理的分区键类型
  protected List<DataType> getPartitionKeyTypes() { // 获取分区键类型列表方法，返回支持的数据类型列表
    return super.getPartitionKeyTypes().stream() // 调用父类方法获取默认的分区键类型列表，并转换为流进行处理
        .filter(type -> type != DataType.TIMESTAMP) // 过滤掉TIMESTAMP类型，因为Cassandra对TIMESTAMP类型有特殊限制或处理方式
        .collect(Collectors.toList()); // 将过滤后的流收集为List并返回，得到Cassandra支持的分区键类型列表
  } // 方法结束
} // 类结束