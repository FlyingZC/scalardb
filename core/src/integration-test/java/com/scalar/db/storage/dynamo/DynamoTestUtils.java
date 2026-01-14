package com.scalar.db.storage.dynamo;

import com.scalar.db.io.DoubleColumn;
import java.util.Random;

public final class DynamoTestUtils { // DynamoDB测试工具类，提供生成符合DynamoDB数值范围限制的Double类型测试数据的方法，用于集成测试中创建合法的Double列值

  public static final double MAX_DYNAMO_DOUBLE_VALUE = 9.99999999999999E125D; // DynamoDB支持的最大Double值常量，用于确保生成的测试数据不超过DynamoDB的数值范围限制
  public static final double MIN_DYNAMO_DOUBLE_VALUE = -9.99999999999999E125D; // DynamoDB支持的最小Double值常量，用于确保生成的测试数据不低于DynamoDB的数值范围限制

  private DynamoTestUtils() {} // 私有构造函数，防止实例化，该类只提供静态工具方法

  public static DoubleColumn getRandomDynamoDoubleValue(Random random, String columnName) { // 生成一个随机的DynamoDB兼容的Double列值，使用给定的随机数生成器和列名创建DoubleColumn对象
    return DoubleColumn.of(columnName, nextDynamoDouble(random)); // 调用nextDynamoDouble方法生成符合DynamoDB范围的随机Double值，并封装为DoubleColumn返回
  }

  public static DoubleColumn getRandomDynamoDoubleColumn(Random random, String columnName) { // 生成一个随机的DynamoDB兼容的Double列（与getRandomDynamoDoubleValue功能相同），使用给定的随机数生成器和列名创建DoubleColumn对象
    return DoubleColumn.of(columnName, nextDynamoDouble(random)); // 调用nextDynamoDouble方法生成符合DynamoDB范围的随机Double值，并封装为DoubleColumn返回
  }

  public static double nextDynamoDouble(Random random) { // 生成一个符合DynamoDB数值范围限制的随机Double值，用于测试场景中需要随机Double数据的情况
    return random // 使用Random对象生成随机数流
        .doubles(1, MIN_DYNAMO_DOUBLE_VALUE, MAX_DYNAMO_DOUBLE_VALUE) // 生成1个在DynamoDB最小值和最大值之间的随机Double数
        .findFirst() // 获取流中的第一个元素（即生成的随机数）
        .orElse(0.0d); // 如果流为空（理论上不会发生），则返回默认值0.0
  }

  public static DoubleColumn getMinDynamoDoubleValue(String columnName) { // 获取DynamoDB支持的最小Double值对应的列对象，用于测试边界条件场景
    return DoubleColumn.of(columnName, MIN_DYNAMO_DOUBLE_VALUE); // 使用给定的列名和最小Double值常量创建DoubleColumn对象
  }

  public static DoubleColumn getMaxDynamoDoubleValue(String columnName) { // 获取DynamoDB支持的最大Double值对应的列对象，用于测试边界条件场景
    return DoubleColumn.of(columnName, MAX_DYNAMO_DOUBLE_VALUE); // 使用给定的列名和最大Double值常量创建DoubleColumn对象
  }
}
