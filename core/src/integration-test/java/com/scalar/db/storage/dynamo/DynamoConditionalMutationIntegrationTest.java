package com.scalar.db.storage.dynamo; // DynamoDB存储引擎的条件变更集成测试包

import com.google.common.collect.Ordering; // 导入Google Guava的Ordering工具类，用于比较操作
import com.scalar.db.api.ConditionalExpression.Operator; // 导入条件表达式操作符枚举
import com.scalar.db.api.DistributedStorageConditionalMutationIntegrationTestBase; // 导入分布式存储条件变更集成测试基类
import com.scalar.db.io.Column; // 导入列数据结构
import com.scalar.db.io.DataType; // 导入数据类型枚举
import java.util.List; // 导入List集合接口
import java.util.Map; // 导入Map映射接口
import java.util.Properties; // 导入Properties配置类
import java.util.Random; // 导入随机数生成类
import java.util.stream.Collectors; // 导入流收集工具

public class DynamoConditionalMutationIntegrationTest // DynamoDB条件变更集成测试类，用于验证DynamoDB存储引擎的条件变更功能，继承自分布式存储条件变更集成测试基类
    extends DistributedStorageConditionalMutationIntegrationTestBase { // 继承基础测试类，复用通用测试逻辑
  @Override // 重写父类方法，获取测试配置属性
  protected Properties getProperties(String testName) { // 获取测试属性配置，参数testName为测试名称，返回Properties配置对象
    return DynamoEnv.getProperties(testName); // 调用DynamoEnv获取DynamoDB相关的测试配置属性
  } // 获取测试属性方法结束

  @Override // 重写父类方法，获取表创建选项
  protected Map<String, String> getCreationOptions() { // 获取表创建选项，返回包含创建配置的Map对象
    return DynamoEnv.getCreationOptions(); // 调用DynamoEnv获取DynamoDB表的创建选项配置
  } // 获取创建选项方法结束

  @Override // 重写父类方法，获取用于测试的操作符和数据类型列表
  protected List<OperatorAndDataType> getOperatorAndDataTypeListForTest() { // 获取测试用的操作符和数据类型组合列表，返回过滤后的列表
    return super.getOperatorAndDataTypeListForTest().stream() // 获取父类的操作符和数据类型列表并转换为流
        .filter( // 对流进行过滤，筛选出符合DynamoDB限制的操作符和数据类型组合
            operatorAndDataType -> { // 过滤条件lambda表达式，参数为操作符和数据类型组合对象
              // DynamoDB only supports the 'equal' and 'not equal' and 'is null' and 'is not null'
              // conditions for BOOLEAN type // DynamoDB对BOOLEAN类型只支持等于、不等于、为空、不为空这四种条件操作符
              if (operatorAndDataType.getDataType() == DataType.BOOLEAN) { // 如果数据类型是布尔类型
                return operatorAndDataType.getOperator() == Operator.EQ // 返回操作符是否为等于操作符
                    || operatorAndDataType.getOperator() == Operator.NE // 或操作符是否为不等于操作符
                    || operatorAndDataType.getOperator() == Operator.IS_NULL // 或操作符是否为空值判断操作符
                    || operatorAndDataType.getOperator() == Operator.IS_NOT_NULL; // 或操作符是否为非空值判断操作符
              } // 布尔类型判断结束
              return true; // 非布尔类型返回true，保留该操作符和数据类型组合
            }) // 过滤条件lambda表达式结束
        .collect(Collectors.toList()); // 将过滤后的流收集为List列表
  } // 获取操作符和数据类型列表方法结束

  @Override // 重写父类方法，生成具有随机值的列
  protected Column<?> getColumnWithRandomValue( // 生成具有随机值的列对象，返回Column对象
      Random random, String columnName, DataType dataType) { // 参数random为随机数生成器，columnName为列名，dataType为数据类型
    if (dataType == DataType.DOUBLE) { // 如果数据类型是双精度浮点类型
      return DynamoTestUtils.getRandomDynamoDoubleColumn(random, columnName); // 调用DynamoTestUtils生成符合DynamoDB规范的双精度随机列
    } // 双精度类型判断结束
    return super.getColumnWithRandomValue(random, columnName, dataType); // 其他类型调用父类方法生成随机列
  } // 生成随机列方法结束

  @Override // 重写父类方法，判断是否应该执行变更操作
  protected boolean shouldMutate( // 判断是否应该执行变更操作，返回布尔值表示是否满足变更条件
      Column<?> initialColumn, Column<?> columnToCompare, Operator operator) { // 参数initialColumn为初始列值，columnToCompare为待比较的列值，operator为条件操作符
    switch (operator) { // 根据操作符类型进行分支判断
      case EQ: // 等于操作符分支
        return Ordering.natural().compare(initialColumn, columnToCompare) == 0; // 使用自然排序比较两列值是否相等
      case NE: // 不等于操作符分支
        return Ordering.natural().compare(initialColumn, columnToCompare) != 0; // 使用自然排序比较两列值是否不相等
      default: // 默认分支，处理其他操作符
        return super.shouldMutate(initialColumn, columnToCompare, operator); // 调用父类方法判断其他操作符的变更条件
    } // switch分支结束
  } // 判断是否变更方法结束
} // 类定义结束
