package com.scalar.db.storage.cosmos; // Cosmos数据库存储条件变更集成测试包

import com.scalar.db.api.ConditionalExpression.Operator; // 导入条件表达式操作符枚举
import com.scalar.db.api.DistributedStorageConditionalMutationIntegrationTestBase; // 导入分布式存储条件变更集成测试基类
import com.scalar.db.io.DataType; // 导入数据类型枚举
import java.util.List; // 导入List集合接口
import java.util.Map; // 导入Map映射接口
import java.util.Properties; // 导入Properties属性类
import java.util.stream.Collectors; // 导入流收集器工具类

public class CosmosConditionalMutationIntegrationTest // Cosmos数据库条件变更集成测试类，用于验证Cosmos DB在条件变更场景下的行为正确性，继承自分布式存储条件变更集成测试基类，专注于测试条件表达式在不同数据类型上的支持情况
    extends DistributedStorageConditionalMutationIntegrationTestBase { // 继承分布式存储条件变更集成测试基类，复用通用测试逻辑
  @Override // 重写父类方法，提供Cosmos DB特定的配置属性
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，参数为测试名称，返回Properties对象包含Cosmos DB连接配置
    return CosmosEnv.getProperties(testName); // 调用CosmosEnv环境工具类获取测试属性配置，包括连接信息、认证凭据等
  }

  @Override // 重写父类方法，定义并发测试使用的线程数
  protected int getThreadNum() { // 获取并发线程数方法，返回用于并发测试的线程数量
    return 3; // 返回固定值3，表示并发测试使用3个线程，可根据Cosmos DB性能特点调整
  }

  @Override // 重写父类方法，提供Cosmos DB特定的创建选项
  protected Map<String, String> getCreationOptions() { // 获取创建选项方法，返回Map包含表创建时需要的Cosmos DB特定配置参数
    return CosmosEnv.getCreationOptions(); // 调用CosmosEnv环境工具类获取创建选项，如吞吐量配置、索引策略等
  }

  @Override // 重写父类方法，根据Cosmos DB的能力过滤支持的操作符和数据类型组合
  protected List<OperatorAndDataType> getOperatorAndDataTypeListForTest() { // 获取用于测试的操作符和数据类型组合列表方法
    return super.getOperatorAndDataTypeListForTest().stream() // 调用父类方法获取所有操作符和数据类型组合，并转换为流进行处理
        .filter( // 使用流过滤方法，筛选出Cosmos DB支持的操作符和数据类型组合
            operatorAndDataType -> { // 对每个操作符和数据类型组合进行判断
              // Cosmos DB only supports the 'equal' and 'not equal' and 'is null' and 'is not null' // 原有注释：Cosmos DB仅支持BLOB类型的等于、不等于、为空、不为空条件
              // conditions for BLOB type // 原有注释续
              if (operatorAndDataType.getDataType() == DataType.BLOB) { // 判断当前数据类型是否为BLOB二进制大对象类型
                return operatorAndDataType.getOperator() == Operator.EQ // 返回是否为等于操作符，Cosmos DB对BLOB类型只支持等值比较
                    || operatorAndDataType.getOperator() == Operator.NE // 或是否为不等于操作符，Cosmos DB对BLOB类型支持不等比较
                    || operatorAndDataType.getOperator() == Operator.IS_NULL // 或是否为空值判断操作符，Cosmos DB对BLOB类型支持空值检查
                    || operatorAndDataType.getOperator() == Operator.IS_NOT_NULL; // 或是否为非空值判断操作符，Cosmos DB对BLOB类型支持非空检查
              }
              return true; // 对于非BLOB类型，返回true表示支持所有操作符，Cosmos DB对其他数据类型支持完整的条件表达式
            })
        .collect(Collectors.toList()); // 将过滤后的流收集为List列表，返回支持的操作符和数据类型组合
  }
} // 类结束，完成Cosmos DB条件变更集成测试类的定义
