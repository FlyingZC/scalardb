package com.scalar.db.storage.cassandra; // Cassandra存储适配器的条件变更集成测试包

import com.google.common.collect.Ordering; // 导入Google Guava的比较器工具类，用于自然排序比较
import com.scalar.db.api.ConditionalExpression.Operator; // 导入条件表达式操作符枚举，如EQ、NE等
import com.scalar.db.api.DistributedStorageConditionalMutationIntegrationTestBase; // 导入分布式存储条件变更集成测试基类，提供测试框架
import com.scalar.db.io.Column; // 导入Column类，表示数据库列数据结构
import java.util.Collections; // 导入Java集合工具类，用于创建单元素不可变集合
import java.util.Map; // 导入Map接口，用于存储键值对
import java.util.Properties; // 导入Properties类，用于存储配置属性

public class CassandraConditionalMutationIntegrationTest // Cassandra条件变更集成测试类，继承自测试基类，专门测试Cassandra存储的条件变更功能
    extends DistributedStorageConditionalMutationIntegrationTestBase { // 继承分布式存储条件变更集成测试基类，复用测试逻辑
  @Override // 重写父类方法，提供Cassandra特定的配置属性
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，参数为测试名称
    return CassandraEnv.getProperties(testName); // 返回Cassandra环境配置属性，包含连接信息等
  }

  @Override // 重写父类方法，提供Cassandra特定的创建选项
  protected Map<String, String> getCreationOptions() { // 获取表创建选项方法，返回键值对形式的配置
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 返回单元素Map，设置Cassandra复制因子为1，用于单节点测试环境
  }

  @Override // 重写父类方法，自定义条件变更的判断逻辑
  protected boolean shouldMutate( // 判断是否应该执行变更的方法，用于验证条件表达式
      Column<?> initialColumn, Column<?> columnToCompare, Operator operator) { // 参数：初始列值、待比较的列值、操作符类型
    switch (operator) { // 根据操作符类型进行分支判断
      case EQ: // 等于操作符情况
        return Ordering.natural().compare(initialColumn, columnToCompare) == 0; // 使用自然排序比较两个列值，相等返回true
      case NE: // 不等于操作符情况
        return Ordering.natural().compare(initialColumn, columnToCompare) != 0; // 使用自然排序比较两个列值，不相等返回true
      default: // 其他操作符情况（如GT、LT、GE、LE等）
        return super.shouldMutate(initialColumn, columnToCompare, operator); // 调用父类默认实现处理其他操作符
    }
  }

  @Override // 重写父类方法，声明Cassandra对时间戳类型的支持情况
  protected boolean isTimestampTypeSupported() { // 判断是否支持时间戳类型的方法
    return false; // 返回false，表示Cassandra存储不支持时间戳类型的条件变更
  }
} // 类结束，Cassandra条件变更集成测试类定义完成
