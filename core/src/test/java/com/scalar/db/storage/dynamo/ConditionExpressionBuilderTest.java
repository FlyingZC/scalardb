package com.scalar.db.storage.dynamo; // DynamoDB存储包，包含DynamoDB相关的存储实现类

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库，用于断言测试结果

import com.scalar.db.api.ConditionBuilder; // 导入条件构建器，用于构建各种条件表达式
import com.scalar.db.api.DeleteIf; // 导入DeleteIf条件，用于删除操作的条件判断
import com.scalar.db.api.PutIf; // 导入PutIf条件，用于Put操作的条件判断
import com.scalar.db.api.PutIfExists; // 导入PutIfExists条件，用于Put操作的存在性判断
import com.scalar.db.api.PutIfNotExists; // 导入PutIfNotExists条件，用于Put操作的非存在性判断
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于在每个测试方法前执行初始化
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法
import org.mockito.MockitoAnnotations; // 导入Mockito注解工具，用于初始化Mock对象

public class ConditionExpressionBuilderTest { // 测试类，用于验证ConditionExpressionBuilder（DynamoDB条件表达式构建器）的各种功能，包括空条件、PutIf、PutIfExists、PutIfNotExists和DeleteIf等条件类型的构建
  private static final String ANY_NAME_1 = "name1"; // 测试用的列名常量1，用于构建条件表达式
  private static final String ANY_NAME_2 = "name2"; // 测试用的列名常量2，用于构建条件表达式
  private static final String ANY_NAME_3 = "name3"; // 测试用的列名常量3，用于构建条件表达式
  private static final String ANY_NAME_4 = "name4"; // 测试用的列名常量4，用于构建条件表达式
  private static final int ANY_INT = 1; // 测试用的整数值常量，用于条件比较

  @BeforeEach // 在每个测试方法执行前运行，用于初始化测试环境
  public void setUp() throws Exception { // 测试初始化方法，打开Mockito注解并立即关闭，确保测试环境干净
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，虽然本测试类没有使用Mock对象，但保持良好的测试习惯
  }

  @Test // 标记为测试方法
  public void build_NoConditionsGiven_ShouldReturnEmpty() { // 测试方法：验证当没有给定任何条件时，构建器应该返回空字符串
    // Arrange // 准备阶段：设置测试所需的对象和数据
    ConditionExpressionBuilder builder = // 创建条件表达式构建器实例
        new ConditionExpressionBuilder( // 使用DynamoDB操作的条件列名别名和条件值别名进行初始化
            DynamoOperation.CONDITION_COLUMN_NAME_ALIAS, DynamoOperation.CONDITION_VALUE_ALIAS); // 这两个别名用于在DynamoDB条件表达式中引用列名和值

    // Act // 执行阶段：调用被测试的方法
    String actual = builder.build(); // 调用构建器的build方法，生成条件表达式字符串

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual).isEqualTo(""); // 断言生成的条件表达式为空字符串，因为没有添加任何条件
  }

  @Test // 标记为测试方法
  public void build_PutIfAcceptCalled_ShouldReturnCondition() { // 测试方法：验证当PutIf条件被接受时，构建器应该返回正确的条件表达式
    // Arrange // 准备阶段：设置测试所需的对象和数据
    PutIf condition = // 创建PutIf条件对象，包含多个条件子句
        ConditionBuilder.putIf(ConditionBuilder.column(ANY_NAME_1).isEqualToInt(ANY_INT)) // 第一个条件：列1等于指定整数值
            .and(ConditionBuilder.column(ANY_NAME_2).isGreaterThanInt(ANY_INT)) // 第二个条件：列2大于指定整数值
            .and(ConditionBuilder.column(ANY_NAME_3).isNullInt()) // 第三个条件：列3为空值
            .and(ConditionBuilder.column(ANY_NAME_4).isNotNullInt()) // 第四个条件：列4不为空值
            .build(); // 构建完整的条件对象
    ConditionExpressionBuilder builder = // 创建条件表达式构建器实例
        new ConditionExpressionBuilder( // 使用DynamoDB操作的条件列名别名和条件值别名进行初始化
            DynamoOperation.CONDITION_COLUMN_NAME_ALIAS, DynamoOperation.CONDITION_VALUE_ALIAS); // 这两个别名用于在DynamoDB条件表达式中引用列名和值

    // Act // 执行阶段：调用被测试的方法
    condition.accept(builder); // 让条件对象访问构建器，将条件信息传递给构建器
    String actual = builder.build(); // 调用构建器的build方法，生成DynamoDB格式的条件表达式字符串

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual) // 断言生成的条件表达式字符串
        .isEqualTo( // 等于预期的DynamoDB条件表达式格式
            "#ccol0 = :cval0 AND #ccol1 > :cval1 " // 包含等于和大于条件的AND组合
                + "AND (attribute_not_exists(#ccol2) OR #ccol2 = :cval2) " // 包含isNull条件，转换为attribute_not_exists或等于null值
                + "AND (attribute_exists(#ccol3) AND NOT #ccol3 = :cval3)"); // 包含isNotNull条件，转换为attribute_exists且不等于null值
  }

  @Test // 标记为测试方法
  public void visit_PutIfExistsAcceptCalled_ShouldReturnEmpty() { // 测试方法：验证当PutIfExists条件被接受时，构建器应该返回空字符串（因为PutIfExists是通过DynamoDB的Put操作本身的存在性检查实现的，不需要额外的条件表达式）
    // Arrange // 准备阶段：设置测试所需的对象和数据
    PutIfExists condition = ConditionBuilder.putIfExists(); // 创建PutIfExists条件对象，表示仅在记录存在时执行Put操作
    ConditionExpressionBuilder builder = // 创建条件表达式构建器实例
        new ConditionExpressionBuilder( // 使用DynamoDB操作的条件列名别名和条件值别名进行初始化
            DynamoOperation.CONDITION_COLUMN_NAME_ALIAS, DynamoOperation.CONDITION_VALUE_ALIAS); // 这两个别名用于在DynamoDB条件表达式中引用列名和值

    // Act // 执行阶段：调用被测试的方法
    condition.accept(builder); // 让条件对象访问构建器，将条件信息传递给构建器
    String actual = builder.build(); // 调用构建器的build方法，生成条件表达式字符串

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual).isEqualTo(""); // 断言生成的条件表达式为空字符串，因为PutIfExists不需要额外的条件表达式
  }

  @Test // 标记为测试方法
  public void visit_PutIfNotExistsAcceptCalled_ShouldReturnEmpty() { // 测试方法：验证当PutIfNotExists条件被接受时，构建器应该返回空字符串（因为PutIfNotExists是通过DynamoDB的Put操作本身的非存在性检查实现的，不需要额外的条件表达式）
    // Arrange // 准备阶段：设置测试所需的对象和数据
    PutIfNotExists condition = ConditionBuilder.putIfNotExists(); // 创建PutIfNotExists条件对象，表示仅在记录不存在时执行Put操作
    ConditionExpressionBuilder builder = // 创建条件表达式构建器实例
        new ConditionExpressionBuilder( // 使用DynamoDB操作的条件列名别名和条件值别名进行初始化
            DynamoOperation.CONDITION_COLUMN_NAME_ALIAS, DynamoOperation.CONDITION_VALUE_ALIAS); // 这两个别名用于在DynamoDB条件表达式中引用列名和值

    // Act // 执行阶段：调用被测试的方法
    condition.accept(builder); // 让条件对象访问构建器，将条件信息传递给构建器
    String actual = builder.build(); // 调用构建器的build方法，生成条件表达式字符串

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual).isEqualTo(""); // 断言生成的条件表达式为空字符串，因为PutIfNotExists不需要额外的条件表达式
  }

  @Test // 标记为测试方法
  public void visit_DeleteIfAcceptCalled_ShouldCallWhere() { // 测试方法：验证当DeleteIf条件被接受时，构建器应该调用where方法并返回正确的条件表达式
    // Arrange // 准备阶段：设置测试所需的对象和数据
    DeleteIf condition = // 创建DeleteIf条件对象，包含多个条件子句
        ConditionBuilder.deleteIf(ConditionBuilder.column(ANY_NAME_1).isEqualToInt(ANY_INT)) // 第一个条件：列1等于指定整数值
            .and(ConditionBuilder.column(ANY_NAME_2).isGreaterThanInt(ANY_INT)) // 第二个条件：列2大于指定整数值
            .and(ConditionBuilder.column(ANY_NAME_3).isNullInt()) // 第三个条件：列3为空值
            .and(ConditionBuilder.column(ANY_NAME_4).isNotNullInt()) // 第四个条件：列4不为空值
            .build(); // 构建完整的条件对象

    ConditionExpressionBuilder builder = // 创建条件表达式构建器实例
        new ConditionExpressionBuilder( // 使用DynamoDB操作的条件列名别名和条件值别名进行初始化
            DynamoOperation.CONDITION_COLUMN_NAME_ALIAS, DynamoOperation.CONDITION_VALUE_ALIAS); // 这两个别名用于在DynamoDB条件表达式中引用列名和值

    // Act // 执行阶段：调用被测试的方法
    condition.accept(builder); // 让条件对象访问构建器，将条件信息传递给构建器
    String actual = builder.build(); // 调用构建器的build方法，生成DynamoDB格式的条件表达式字符串

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual) // 断言生成的条件表达式字符串
        .isEqualTo( // 等于预期的DynamoDB条件表达式格式
            "#ccol0 = :cval0 AND #ccol1 > :cval1 " // 包含等于和大于条件的AND组合
                + "AND (attribute_not_exists(#ccol2) OR #ccol2 = :cval2) " // 包含isNull条件，转换为attribute_not_exists或等于null值
                + "AND (attribute_exists(#ccol3) AND NOT #ccol3 = :cval3)"); // 包含isNotNull条件，转换为attribute_exists且不等于null值
  }
} // 类定义结束
