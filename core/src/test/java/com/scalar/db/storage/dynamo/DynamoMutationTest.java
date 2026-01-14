package com.scalar.db.storage.dynamo; // Dynamo存储实现的测试包

import static org.assertj.core.api.Assertions.assertThat; // 导入断言库，用于验证测试结果
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于配置模拟对象的行为

import com.scalar.db.api.ConditionBuilder; // 导入条件构建器，用于构建Put操作的条件
import com.scalar.db.api.Put; // 导入Put操作类，表示数据库插入或更新操作
import com.scalar.db.api.PutIf; // 导入PutIf条件接口，表示Put操作的条件约束
import com.scalar.db.api.TableMetadata; // 导入表元数据类，包含表的分区键、聚类键等信息
import com.scalar.db.io.Key; // 导入Key类，表示数据库记录的键
import java.util.Collections; // 导入集合工具类
import java.util.HashMap; // 导入HashMap，用于存储键值对映射
import java.util.LinkedHashSet; // 导入LinkedHashSet，用于保持插入顺序的集合
import java.util.Map; // 导入Map接口
import org.junit.jupiter.api.BeforeEach; // 导入BeforeEach注解，表示在每个测试方法前执行
import org.junit.jupiter.api.Test; // 导入Test注解，标记测试方法
import org.mockito.Mock; // 导入Mock注解，用于创建模拟对象
import org.mockito.MockitoAnnotations; // 导入MockitoAnnotations，用于初始化模拟对象
import software.amazon.awssdk.services.dynamodb.model.AttributeValue; // 导入DynamoDB的AttributeValue类，表示属性值

public class DynamoMutationTest { // DynamoMutation类的单元测试类，用于测试DynamoDB的Mutation操作转换逻辑
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 定义任意命名空间名称常量，用于测试
  private static final String ANY_TABLE_NAME = "table"; // 定义任意表名称常量，用于测试
  private static final String ANY_NAME_1 = "name1"; // 定义任意列名常量1，用于测试
  private static final String ANY_NAME_2 = "name2"; // 定义任意列名常量2，用于测试
  private static final String ANY_NAME_3 = "name3"; // 定义任意列名常量3，用于测试
  private static final String ANY_NAME_4 = "name4"; // 定义任意列名常量4，用于测试
  private static final String ANY_TEXT_1 = "text1"; // 定义任意文本值常量1，用于测试
  private static final String ANY_TEXT_2 = "text2"; // 定义任意文本值常量2，用于测试
  private static final int ANY_INT_1 = 1; // 定义任意整数值常量1，用于测试
  private static final int ANY_INT_2 = 2; // 定义任意整数值常量2，用于测试
  private static final int ANY_INT_3 = 3; // 定义任意整数值常量3，用于测试

  @Mock private TableMetadata metadata; // 使用Mock注解创建TableMetadata的模拟对象，用于测试

  @BeforeEach // 在每个测试方法执行前运行此方法
  public void setUp() throws Exception { // 测试设置方法，初始化测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化所有使用@Mock注解的模拟对象

    when(metadata.getPartitionKeyNames()) // 配置模拟对象的行为，当调用getPartitionKeyNames方法时
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的LinkedHashSet，模拟分区键名称
  }

  private Put preparePut() { // 辅助方法，准备一个Put操作对象用于测试
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键对象，使用ANY_NAME_1作为键名，ANY_TEXT_1作为值
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键对象，使用ANY_NAME_2作为键名，ANY_TEXT_2作为值
    return Put.newBuilder() // 开始构建Put操作对象
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .intValue(ANY_NAME_3, ANY_INT_1) // 添加整数值列，列名为ANY_NAME_3，值为ANY_INT_1
        .intValue(ANY_NAME_4, ANY_INT_2) // 添加整数值列，列名为ANY_NAME_4，值为ANY_INT_2
        .build(); // 构建Put对象
  }

  @Test // 标记为测试方法
  public void getIfNotExistsCondition_PutGiven_ShouldReturnCondition() { // 测试方法：验证getIfNotExistsCondition方法能正确返回"如果不存在"的条件表达式
    // Arrange // 准备阶段：设置测试数据
    Put put = preparePut(); // 准备一个Put操作对象
    DynamoMutation dynamoMutation = new DynamoMutation(put, metadata); // 创建DynamoMutation对象，传入Put对象和元数据

    // Act // 执行阶段：调用被测试的方法
    String actual = dynamoMutation.getIfNotExistsCondition(); // 调用getIfNotExistsCondition方法，获取条件表达式字符串

    // Assert // 验证阶段：验证结果是否符合预期
    assertThat(actual) // 使用断言验证actual的值
        .isEqualTo( // 期望等于
            "attribute_not_exists(" // DynamoDB条件表达式：属性不存在
                + DynamoOperation.PARTITION_KEY // 分区键常量
                + ") AND attribute_not_exists(" // 并且聚类键也不存在
                + DynamoOperation.CLUSTERING_KEY // 聚类键常量
                + ")"); // 闭合括号
  }

  @Test // 标记为测试方法
  public void getIfExistsCondition_PutGiven_ShouldReturnCondition() { // 测试方法：验证getIfExistsCondition方法能正确返回"如果存在"的条件表达式
    // Arrange // 准备阶段：设置测试数据
    Put put = preparePut(); // 准备一个Put操作对象
    DynamoMutation dynamoMutation = new DynamoMutation(put, metadata); // 创建DynamoMutation对象

    // Act // 执行阶段
    String actual = dynamoMutation.getIfExistsCondition(); // 调用getIfExistsCondition方法

    // Assert // 验证阶段
    assertThat(actual) // 验证结果
        .isEqualTo( // 期望等于
            "attribute_exists(" // DynamoDB条件表达式：属性存在
                + DynamoOperation.PARTITION_KEY // 分区键存在
                + ") AND attribute_exists(" // 并且聚类键也存在
                + DynamoOperation.CLUSTERING_KEY // 聚类键常量
                + ")"); // 闭合括号
  }

  @Test // 标记为测试方法
  public void getCondition_PutGiven_ShouldReturnCondition() { // 测试方法：验证getCondition方法能正确将ScalarDB的条件转换为DynamoDB的条件表达式
    // Arrange // 准备阶段
    PutIf conditions = // 创建PutIf条件对象
        ConditionBuilder.putIf(ConditionBuilder.column(ANY_NAME_3).isEqualToInt(ANY_INT_3)) // 构建条件：列ANY_NAME_3等于ANY_INT_3
            .and(ConditionBuilder.column(ANY_NAME_4).isGreaterThanInt(ANY_INT_3)) // 并且列ANY_NAME_4大于ANY_INT_3
            .build(); // 构建条件对象
    Put put = Put.newBuilder(preparePut()).condition(conditions).build(); // 创建带有条件的Put对象

    DynamoMutation dynamoMutation = new DynamoMutation(put, metadata); // 创建DynamoMutation对象

    // Act // 执行阶段
    String actual = dynamoMutation.getCondition(); // 调用getCondition方法获取条件表达式

    // Assert // 验证阶段
    assertThat(actual) // 验证结果
        .isEqualTo( // 期望等于
            DynamoOperation.CONDITION_COLUMN_NAME_ALIAS // 条件列名别名
                + "0 = " // 等于
                + DynamoOperation.CONDITION_VALUE_ALIAS // 条件值别名
                + "0 AND " // 并且
                + DynamoOperation.CONDITION_COLUMN_NAME_ALIAS // 第二个条件列名别名
                + "1 > " // 大于
                + DynamoOperation.CONDITION_VALUE_ALIAS // 第二个条件值别名
                + "1"); // 第二个条件值索引
  }

  @Test // 标记为测试方法
  public void getConditionColumnMap_PutGiven_ShouldReturnCondition() { // 测试方法：验证getConditionColumnMap方法能正确返回条件列名的映射关系
    // Arrange // 准备阶段
    PutIf conditions = // 创建PutIf条件
        ConditionBuilder.putIf(ConditionBuilder.column(ANY_NAME_3).isEqualToInt(ANY_INT_3)) // 第一个条件
            .and(ConditionBuilder.column(ANY_NAME_4).isGreaterThanInt(ANY_INT_3)) // 第二个条件
            .build(); // 构建条件对象
    Put put = Put.newBuilder(preparePut()).condition(conditions).build(); // 创建带有条件的Put对象

    Map<String, String> expected = new HashMap<>(); // 创建期望的映射结果
    expected.put(DynamoOperation.CONDITION_COLUMN_NAME_ALIAS + "0", ANY_NAME_3); // 映射别名0到列名ANY_NAME_3
    expected.put(DynamoOperation.CONDITION_COLUMN_NAME_ALIAS + "1", ANY_NAME_4); // 映射别名1到列名ANY_NAME_4

    DynamoMutation dynamoMutation = new DynamoMutation(put, metadata); // 创建DynamoMutation对象

    // Act // 执行阶段
    Map<String, String> conditionColumnMap = dynamoMutation.getConditionColumnMap(); // 调用getConditionColumnMap方法

    // Assert // 验证阶段
    assertThat(conditionColumnMap).isEqualTo(expected); // 验证返回的映射与期望一致
  }

  @Test // 标记为测试方法
  public void getUpdateExpression_PutWithIfExistsGiven_ShouldReturnExpression() { // 测试方法：验证getUpdateExpression方法能正确生成DynamoDB的更新表达式
    // Arrange // 准备阶段
    Put put = Put.newBuilder(preparePut()).condition(ConditionBuilder.putIfExists()).build(); // 创建带有putIfExists条件的Put对象
    DynamoMutation dynamoMutation = new DynamoMutation(put, metadata); // 创建DynamoMutation对象

    // Act // 执行阶段
    String actual = dynamoMutation.getUpdateExpression(); // 调用getUpdateExpression方法获取更新表达式

    // Assert // 验证阶段
    assertThat(actual) // 验证结果
        .isEqualTo( // 期望等于
            "SET " // DynamoDB更新表达式的SET关键字
                + DynamoOperation.COLUMN_NAME_ALIAS // 列名别名
                + "0 = " // 赋值
                + DynamoOperation.VALUE_ALIAS // 值别名
                + "0, " // 第一个赋值表达式结束
                + DynamoOperation.COLUMN_NAME_ALIAS // 第二个列名别名
                + "1 = " // 赋值
                + DynamoOperation.VALUE_ALIAS // 第二个值别名
                + "1"); // 第二个赋值表达式结束
  }

  @Test // 标记为测试方法
  public void getConditionBindMap_PutWithPutIfGiven_ShouldReturnBindMap() { // 测试方法：验证getConditionBindMap方法能正确返回条件值的绑定映射
    // Arrange // 准备阶段
    PutIf conditions = // 创建PutIf条件
        ConditionBuilder.putIf(ConditionBuilder.column(ANY_NAME_3).isEqualToInt(ANY_INT_3)) // 第一个条件
            .and(ConditionBuilder.column(ANY_NAME_4).isGreaterThanInt(ANY_INT_3)) // 第二个条件
            .build(); // 构建条件对象
    Put put = Put.newBuilder(preparePut()).condition(conditions).build(); // 创建带有条件的Put对象
    Map<String, AttributeValue> expected = new HashMap<>(); // 创建期望的绑定映射
    expected.put( // 添加第一个条件值
        DynamoOperation.CONDITION_VALUE_ALIAS + "0", // 条件值别名0
        AttributeValue.builder().n(String.valueOf(ANY_INT_3)).build()); // 创建数值类型的AttributeValue
    expected.put( // 添加第二个条件值
        DynamoOperation.CONDITION_VALUE_ALIAS + "1", // 条件值别名1
        AttributeValue.builder().n(String.valueOf(ANY_INT_3)).build()); // 创建数值类型的AttributeValue

    DynamoMutation dynamoMutation = new DynamoMutation(put, metadata); // 创建DynamoMutation对象

    // Act // 执行阶段
    Map<String, AttributeValue> actual = dynamoMutation.getConditionBindMap(); // 调用getConditionBindMap方法

    // Assert // 验证阶段
    assertThat(actual).isEqualTo(expected); // 验证返回的绑定映射与期望一致
  }

  @Test // 标记为测试方法
  public void getValueBindMap_PutWithPutIfExistsGiven_ShouldReturnBindMap() { // 测试方法：验证getValueBindMap方法能正确返回值的绑定映射
    // Arrange // 准备阶段
    Put put = Put.newBuilder(preparePut()).condition(ConditionBuilder.putIfExists()).build(); // 创建带有putIfExists条件的Put对象
    Map<String, AttributeValue> expected = new HashMap<>(); // 创建期望的绑定映射
    expected.put( // 添加第一个值
        DynamoOperation.VALUE_ALIAS + "0", // 值别名0
        AttributeValue.builder().n(String.valueOf(ANY_INT_1)).build()); // 创建数值类型的AttributeValue，值为ANY_INT_1
    expected.put( // 添加第二个值
        DynamoOperation.VALUE_ALIAS + "1", // 值别名1
        AttributeValue.builder().n(String.valueOf(ANY_INT_2)).build()); // 创建数值类型的AttributeValue，值为ANY_INT_2

    DynamoMutation dynamoMutation = new DynamoMutation(put, metadata); // 创建DynamoMutation对象

    // Act // 执行阶段
    Map<String, AttributeValue> actual = dynamoMutation.getValueBindMap(); // 调用getValueBindMap方法

    // Assert // 验证阶段
    assertThat(actual).isEqualTo(expected); // 验证返回的绑定映射与期望一致
  }

  @Test // 标记为测试方法
  public void getValueBindMap_PutWithNullValueGiven_ShouldReturnBindMap() { // 测试方法：验证getValueBindMap方法能正确处理null值
    // Arrange // 准备阶段
    Put put = Put.newBuilder(preparePut()).intValue(ANY_NAME_3, null).build(); // 创建Put对象，将ANY_NAME_3列的值设置为null
    Map<String, AttributeValue> expected = new HashMap<>(); // 创建期望的绑定映射
    expected.put(DynamoOperation.VALUE_ALIAS + "0", AttributeValue.builder().nul(true).build()); // 添加null值，使用nul(true)表示NULL类型
    expected.put( // 添加第二个值
        DynamoOperation.VALUE_ALIAS + "1", // 值别名1
        AttributeValue.builder().n(String.valueOf(ANY_INT_2)).build()); // 创建数值类型的AttributeValue，值为ANY_INT_2

    DynamoMutation dynamoMutation = new DynamoMutation(put, metadata); // 创建DynamoMutation对象

    // Act // 执行阶段
    Map<String, AttributeValue> actual = dynamoMutation.getValueBindMap(); // 调用getValueBindMap方法

    // Assert // 验证阶段
    assertThat(actual).isEqualTo(expected); // 验证返回的绑定映射与期望一致，包括null值的正确处理
  }
}