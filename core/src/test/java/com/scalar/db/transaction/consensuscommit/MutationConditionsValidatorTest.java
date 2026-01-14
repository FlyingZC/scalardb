package com.scalar.db.transaction.consensuscommit; // 声明测试类所在的包路径，属于共识提交事务模块

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写更流畅的断言
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的any匹配器，用于模拟方法参数
import static org.mockito.Mockito.doReturn; // 导入Mockito的doReturn方法，用于设置模拟对象的返回值
import static org.mockito.Mockito.mock; // 导入Mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于设置模拟对象的行为

import com.google.common.collect.ImmutableList; // 导入Guava的不可变列表类，用于创建不可修改的列表
import com.google.common.collect.ImmutableMap; // 导入Guava的不可变映射类，用于创建不可修改的映射
import com.scalar.db.api.ConditionBuilder; // 导入条件构建器，用于构建PutIf和DeleteIf等条件
import com.scalar.db.api.ConditionalExpression; // 导入条件表达式类，表示单个条件
import com.scalar.db.api.ConditionalExpression.Operator; // 导入条件操作符枚举，如EQ、GT、LT等
import com.scalar.db.api.Delete; // 导入Delete操作类，表示删除操作
import com.scalar.db.api.DeleteIf; // 导入DeleteIf条件类，表示删除时的条件
import com.scalar.db.api.DeleteIfExists; // 导入DeleteIfExists条件类，表示仅在记录存在时删除
import com.scalar.db.api.Mutation; // 导入Mutation接口，表示变更操作的基类
import com.scalar.db.api.MutationCondition; // 导入变更条件接口，表示变更操作的条件
import com.scalar.db.api.Put; // 导入Put操作类，表示插入或更新操作
import com.scalar.db.api.PutIf; // 导入PutIf条件类，表示插入或更新时的条件
import com.scalar.db.api.PutIfExists; // 导入PutIfExists条件类，表示仅在记录存在时插入或更新
import com.scalar.db.api.PutIfNotExists; // 导入PutIfNotExists条件类，表示仅在记录不存在时插入
import com.scalar.db.exception.transaction.UnsatisfiedConditionException; // 导入条件不满足异常，当条件验证失败时抛出
import com.scalar.db.io.Column; // 导入列类，表示数据库中的列值
import java.util.List; // 导入Java标准列表接口
import java.util.Optional; // 导入Java标准Optional类，用于可能为空的值
import javax.annotation.Nullable; // 导入可空注解，用于标记可能为null的参数或返回值
import org.assertj.core.api.Assertions; // 导入AssertJ核心断言类
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，在每个测试方法前执行
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于自动创建模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito注解初始化类，用于启用@Mock注解

public class MutationConditionsValidatorTest { // 测试类，用于验证变更条件验证器的功能，测试各种条件场景下的验证逻辑

  private static final String TRANSACTION_ID = "id"; // 定义常量事务ID，用于在测试中标识事务

  private MutationConditionsValidator validator; // 声明被测试的变更条件验证器实例
  @Mock private TransactionResult existingRecord; // 使用@Mock注解模拟现有记录，代表数据库中已存在的记录
  @Mock private Put put; // 使用@Mock注解模拟Put操作对象
  @Mock private Delete delete; // 使用@Mock注解模拟Delete操作对象
  @Mock private PutIf putIf; // 使用@Mock注解模拟PutIf条件对象
  @Mock private PutIfExists putIfExists; // 使用@Mock注解模拟PutIfExists条件对象
  @Mock private PutIfNotExists putIfNotExists; // 使用@Mock注解模拟PutIfNotExists条件对象
  @Mock private DeleteIf deleteIf; // 使用@Mock注解模拟DeleteIf条件对象
  @Mock private DeleteIfExists deleteIfExists; // 使用@Mock注解模拟DeleteIfExists条件对象
  private static final String C1 = "col_1"; // 定义常量列名C1，用于测试条件表达式
  private static final String C2 = "col_2"; // 定义常量列名C2，用于测试条件表达式
  private static final String C3 = "col_3"; // 定义常量列名C3，用于测试条件表达式

  @BeforeEach // 在每个测试方法执行前运行，用于初始化测试环境
  public void setUp() throws Exception { // 设置方法，初始化测试所需的模拟对象和验证器
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，创建所有@Mock标记的模拟对象
    validator = new MutationConditionsValidator(); // 创建变更条件验证器实例，准备进行测试
  }

  @Test // 标记为测试方法
  public void
      validateConditionIsSatisfied_WithPutIfConditionWhenRecordDoesNotExist_ShouldThrowUnsatisfiedConditionException() { // 测试方法：验证当使用PutIf条件且记录不存在时，应抛出条件不满足异常
    // Arrange
    prepareMutationWithCondition(put, putIf); // 准备测试数据，为Put操作设置PutIf条件

    // Act Assert
    Assertions.assertThatThrownBy( // 使用AssertJ验证抛出的异常
            () -> validator.checkIfConditionIsSatisfied(put, null, TRANSACTION_ID)) // 调用验证器检查条件是否满足，传入null表示记录不存在
        .isInstanceOf(UnsatisfiedConditionException.class); // 验证抛出的异常类型为UnsatisfiedConditionException
  }

  @Test // 标记为测试方法
  public void
      validateConditionIsSatisfied_WithPutIfExistsConditionWhenRecordDoesNotExist_ShouldThrowUnsatisfiedConditionException() { // 测试方法：验证当使用PutIfExists条件且记录不存在时，应抛出条件不满足异常
    // Arrange
    prepareMutationWithCondition(put, putIfExists); // 准备测试数据，为Put操作设置PutIfExists条件

    // Act Assert
    Assertions.assertThatThrownBy( // 使用AssertJ验证抛出的异常
            () -> validator.checkIfConditionIsSatisfied(put, null, TRANSACTION_ID)) // 调用验证器检查条件是否满足，传入null表示记录不存在
        .isInstanceOf(UnsatisfiedConditionException.class); // 验证抛出的异常类型为UnsatisfiedConditionException
  }

  @Test // 标记为测试方法
  public void
      validateConditionIsSatisfied_WithPutIfExistsConditionWhenRecordExists_ShouldNotThrow() { // 测试方法：验证当使用PutIfExists条件且记录存在时，不应抛出异常
    // Arrange
    prepareMutationWithCondition(put, putIfExists); // 准备测试数据，为Put操作设置PutIfExists条件

    // Act Assert
    Assertions.assertThatCode( // 使用AssertJ验证代码执行不抛出异常
            () -> validator.checkIfConditionIsSatisfied(put, existingRecord, TRANSACTION_ID)) // 调用验证器检查条件是否满足，传入existingRecord表示记录存在
        .doesNotThrowAnyException(); // 验证不抛出任何异常
  }

  @Test // 标记为测试方法
  public void
      validateConditionIsSatisfied_WithPutIfNotExistsConditionWhenRecordExists_ShouldThrowUnsatisfiedConditionException() { // 测试方法：验证当使用PutIfNotExists条件且记录存在时，应抛出条件不满足异常
    // Arrange
    prepareMutationWithCondition(put, putIfNotExists); // 准备测试数据，为Put操作设置PutIfNotExists条件

    // Act Assert
    Assertions.assertThatThrownBy( // 使用AssertJ验证抛出的异常
            () -> validator.checkIfConditionIsSatisfied(put, existingRecord, TRANSACTION_ID)) // 调用验证器检查条件是否满足，传入existingRecord表示记录存在
        .isInstanceOf(UnsatisfiedConditionException.class); // 验证抛出的异常类型为UnsatisfiedConditionException
  }

  @Test // 标记为测试方法
  public void
      validateConditionIsSatisfied_WithPutIfNotExistsConditionWhenRecordDoesNotExist_ShouldNotThrow() { // 测试方法：验证当使用PutIfNotExists条件且记录不存在时，不应抛出异常
    // Arrange
    prepareMutationWithCondition(put, putIfNotExists); // 准备测试数据，为Put操作设置PutIfNotExists条件

    // Act Assert
    Assertions.assertThatCode( // 使用AssertJ验证代码执行不抛出异常
            () -> validator.checkIfConditionIsSatisfied(put, null, TRANSACTION_ID)) // 调用验证器检查条件是否满足，传入null表示记录不存在
        .doesNotThrowAnyException(); // 验证不抛出任何异常
  }

  @Test // 标记为测试方法
  public void
      validateConditionIsSatisfied_WithDeleteIfConditionWhenRecordDoesNotExist_ShouldThrowUnsatisfiedConditionException() { // 测试方法：验证当使用DeleteIf条件且记录不存在时，应抛出条件不满足异常
    // Arrange
    prepareMutationWithCondition(delete, deleteIf); // 准备测试数据，为Delete操作设置DeleteIf条件

    // Act Assert
    Assertions.assertThatThrownBy( // 使用AssertJ验证抛出的异常
            () -> validator.checkIfConditionIsSatisfied(delete, null, TRANSACTION_ID)) // 调用验证器检查条件是否满足，传入null表示记录不存在
        .isInstanceOf(UnsatisfiedConditionException.class); // 验证抛出的异常类型为UnsatisfiedConditionException
  }

  @Test // 标记为测试方法
  public void
      validateConditionIsSatisfied_WithDeleteIfExistsConditionWhenRecordDoesNotExist_ShouldThrowUnsatisfiedConditionException() { // 测试方法：验证当使用DeleteIfExists条件且记录不存在时，应抛出条件不满足异常
    // Arrange
    prepareMutationWithCondition(delete, deleteIfExists); // 准备测试数据，为Delete操作设置DeleteIfExists条件

    // Act Assert
    Assertions.assertThatThrownBy( // 使用AssertJ验证抛出的异常
            () -> validator.checkIfConditionIsSatisfied(delete, null, TRANSACTION_ID)) // 调用验证器检查条件是否满足，传入null表示记录不存在
        .isInstanceOf(UnsatisfiedConditionException.class); // 验证抛出的异常类型为UnsatisfiedConditionException
  }

  @Test // 标记为测试方法
  public void
      validateConditionIsSatisfied_WithDeleteIfExistsConditionWhenRecordExists_ShouldNotThrow() { // 测试方法：验证当使用DeleteIfExists条件且记录存在时，不应抛出异常
    // Arrange
    prepareMutationWithCondition(delete, deleteIfExists); // 准备测试数据，为Delete操作设置DeleteIfExists条件

    // Act Assert
    Assertions.assertThatCode( // 使用AssertJ验证代码执行不抛出异常
            () -> validator.checkIfConditionIsSatisfied(delete, existingRecord, TRANSACTION_ID)) // 调用验证器检查条件是否满足，传入existingRecord表示记录存在
        .doesNotThrowAnyException(); // 验证不抛出任何异常
  }

  private void prepareMutationWithCondition(Mutation mutation, MutationCondition condition) { // 私有辅助方法：为变更操作设置条件
    when(mutation.getCondition()).thenReturn(Optional.of(condition)); // 使用Mockito设置mutation对象的getCondition方法返回包含条件的Optional
  }

  @Test // 标记为测试方法
  public void
      validateConditionIsSatisfied_ForPutIfAndDeleteIfWithSingleConditionWhenRecordExists_ShouldThrowUnsatisfiedConditionExceptionIfConditionIsNotSatisfied() { // 测试方法：验证当记录存在时，PutIf和DeleteIf的单个条件不满足时应抛出异常
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.EQ, 0, false, true); // 测试等于操作符，比较结果为0，记录列非空，条件应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.EQ, -1, false, false); // 测试等于操作符，比较结果为-1，记录列非空，条件不应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.NE, 0, false, false); // 测试不等于操作符，比较结果为0，记录列非空，条件不应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.NE, -1, false, true); // 测试不等于操作符，比较结果为-1，记录列非空，条件应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.GT, null, true, false); // 测试大于操作符，比较结果为null，记录列为空，条件不应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.GT, -1, false, false); // 测试大于操作符，比较结果为-1，记录列非空，条件不应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.GT, 0, false, false); // 测试大于操作符，比较结果为0，记录列非空，条件不应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.GT, 1, false, true); // 测试大于操作符，比较结果为1，记录列非空，条件应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.GTE, null, true, false); // 测试大于等于操作符，比较结果为null，记录列为空，条件不应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.GTE, -1, false, false); // 测试大于等于操作符，比较结果为-1，记录列非空，条件不应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.GTE, 0, false, true); // 测试大于等于操作符，比较结果为0，记录列非空，条件应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.GTE, 1, false, true); // 测试大于等于操作符，比较结果为1，记录列非空，条件应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.LT, null, true, false); // 测试小于操作符，比较结果为null，记录列为空，条件不应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.LT, -1, false, true); // 测试小于操作符，比较结果为-1，记录列非空，条件应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.LT, 0, false, false); // 测试小于操作符，比较结果为0，记录列非空，条件不应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.LT, 1, false, false); // 测试小于操作符，比较结果为1，记录列非空，条件不应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.LTE, null, true, false); // 测试小于等于操作符，比较结果为null，记录列为空，条件不应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.LTE, -1, false, true); // 测试小于等于操作符，比较结果为-1，记录列非空，条件应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.LTE, 0, false, true); // 测试小于等于操作符，比较结果为0，记录列非空，条件应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.LTE, 1, false, false); // 测试小于等于操作符，比较结果为1，记录列非空，条件不应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.LT, null, true, false); // 测试小于操作符，比较结果为null，记录列为空，条件不应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.IS_NULL, null, false, false); // 测试IS_NULL操作符，记录列非空，条件不应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.IS_NULL, null, true, true); // 测试IS_NULL操作符，记录列为空，条件应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.IS_NOT_NULL, null, false, true); // 测试IS_NOT_NULL操作符，记录列非空，条件应满足
    assertWithSingleConditionForPutIfAndDeleteIf(Operator.IS_NOT_NULL, null, true, false); // 测试IS_NOT_NULL操作符，记录列为空，条件不应满足
  }

  @Test // 标记为测试方法
  public void
      validateConditionIsSatisfied_ForPutIfAndDeleteIfWithSeveralConditionsWhenRecordExists_ShouldThrowUnsatisfiedConditionExceptionIfConditionIsNotValidated() { // 测试方法：验证当记录存在时，PutIf和DeleteIf的多个条件中任意一个不满足时应抛出异常
    for (boolean isCondition1Satisfied : ImmutableList.of(true, false)) { // 遍历条件1的满足状态（true和false）
      for (boolean isCondition2Satisfied : ImmutableList.of(true, false)) { // 遍历条件2的满足状态（true和false）
        for (boolean isCondition3Satisfied : ImmutableList.of(true, false)) { // 遍历条件3的满足状态（true和false）
          assertWithThreeConditionsForPutIfAndDeleteIf( // 调用断言方法验证三个条件的组合
              isCondition1Satisfied, isCondition2Satisfied, isCondition3Satisfied); // 传入三个条件的满足状态
        }
      }
    }
  }

  /**
   * Assert if the condition is satisfied for PutIf and DeleteIf conditions
   *
   * @param operator the condition operator
   * @param compareResult to mock the comparison result between the existing record column and the
   *     condition column. Set to null to not mock the comparison call
   * @param isExistingRecordColumnNull set to true if the existing record column is null
   * @param isConditionSatisfied set to true if the condition should be satisfied
   */
  private void assertWithSingleConditionForPutIfAndDeleteIf( // 私有辅助方法：断言PutIf和DeleteIf的单个条件是否满足
      Operator operator, // 条件操作符参数，如EQ、GT、LT等
      @Nullable Integer compareResult, // 比较结果参数，用于模拟现有记录列与条件列的比较结果，null表示不模拟比较调用
      boolean isExistingRecordColumnNull, // 布尔参数，表示现有记录列是否为null
      boolean isConditionSatisfied) { // 布尔参数，表示条件是否应该满足
    // Act Assert
    Column<?> existingRecordColumn = mock(Column.class); // 模拟现有记录的列对象
    Column<?> conditionalExpressionColumn = mock(Column.class); // 模拟条件表达式的列对象
    when(conditionalExpressionColumn.getName()).thenReturn(C1); // 设置条件列的名称为C1
    when(existingRecord.getColumns()).thenReturn(ImmutableMap.of(C1, existingRecordColumn)); // 设置现有记录的列映射，包含C1列
    ConditionalExpression conditionalExpression = mock(ConditionalExpression.class); // 模拟条件表达式对象
    doReturn(conditionalExpressionColumn).when(conditionalExpression).getColumn(); // 设置条件表达式的列
    when(conditionalExpression.getOperator()).thenReturn(operator); // 设置条件表达式的操作符
    // Assert on a Put operation with PutIf and Delete operation with DeleteIf
    for (Mutation mutation : prepareMutationOperations(ImmutableList.of(conditionalExpression))) { // 遍历准备好的变更操作（Put和Delete）
      if (isExistingRecordColumnNull) { // 如果现有记录列为空
        when(existingRecordColumn.hasNullValue()).thenReturn(true); // 设置现有记录列的hasNullValue方法返回true
      } else if (compareResult != null) { // 否则如果比较结果不为null
        // mock the comparison between the existing record column and the condition column
        when(existingRecordColumn.compareTo(any())).thenReturn(compareResult); // 设置现有记录列的compareTo方法返回指定的比较结果
      }
      if (isConditionSatisfied) { // 如果条件应该满足
        Assertions.assertThatCode(() -> validateConditionIsSatisfied(mutation, existingRecord)) // 验证调用不抛出异常
            .doesNotThrowAnyException(); // 断言不抛出任何异常
      } else { // 否则条件不应该满足
        Assertions.assertThatThrownBy(() -> validateConditionIsSatisfied(mutation, existingRecord)) // 验证调用抛出异常
            .isInstanceOf(UnsatisfiedConditionException.class) // 断言异常类型为UnsatisfiedConditionException
            .hasMessageContaining(C1); // 断言异常消息包含列名C1
      }
    }
  }

  private void assertWithThreeConditionsForPutIfAndDeleteIf( // 私有辅助方法：断言PutIf和DeleteIf的三个条件是否满足
      boolean isCondition1Satisfied, boolean isCondition2Satisfied, boolean isCondition3Satisfied) { // 三个条件的满足状态参数
    Column<?> existingRecordColumn1 = mock(Column.class); // 模拟现有记录的第一个列对象
    Column<?> existingRecordColumn2 = mock(Column.class); // 模拟现有记录的第二个列对象
    Column<?> existingRecordColumn3 = mock(Column.class); // 模拟现有记录的第三个列对象
    when(existingRecord.getColumns()) // 设置现有记录的列映射
        .thenReturn( // 返回不可变映射
            ImmutableMap.of( // 包含三个列
                C1, existingRecordColumn1, C2, existingRecordColumn2, C3, existingRecordColumn3)); // 列名与列对象的映射
    // The first condition operator is 'Equal'
    ConditionalExpression conditionalExpression1 = mock(ConditionalExpression.class); // 模拟第一个条件表达式
    Column<?> conditionalExpressionColumn1 = mock(Column.class); // 模拟第一个条件表达式的列对象
    when(conditionalExpressionColumn1.getName()).thenReturn(C1); // 设置第一个条件列的名称为C1
    doReturn(conditionalExpressionColumn1).when(conditionalExpression1).getColumn(); // 设置第一个条件表达式的列
    when(conditionalExpression1.getOperator()).thenReturn(Operator.EQ); // 设置第一个条件表达式的操作符为等于
    if (isCondition1Satisfied) { // 如果第一个条件应该满足
      when(existingRecordColumn1.compareTo(any())).thenReturn(0); // 设置第一个现有记录列的比较结果为0（相等）
    } else { // 否则第一个条件不应该满足
      when(existingRecordColumn1.compareTo(any())).thenReturn(-1); // 设置第一个现有记录列的比较结果为-1（不相等）
    }
    // The second condition operator is 'GreaterThan'
    ConditionalExpression conditionalExpression2 = mock(ConditionalExpression.class); // 模拟第二个条件表达式
    Column<?> conditionalExpressionColumn2 = mock(Column.class); // 模拟第二个条件表达式的列对象
    when(conditionalExpressionColumn2.getName()).thenReturn(C2); // 设置第二个条件列的名称为C2
    doReturn(conditionalExpressionColumn2).when(conditionalExpression2).getColumn(); // 设置第二个条件表达式的列
    when(conditionalExpression2.getOperator()).thenReturn(Operator.GT); // 设置第二个条件表达式的操作符为大于
    if (isCondition2Satisfied) { // 如果第二个条件应该满足
      when(existingRecordColumn2.compareTo(any())).thenReturn(1); // 设置第二个现有记录列的比较结果为1（大于）
    } else { // 否则第二个条件不应该满足
      when(existingRecordColumn2.compareTo(any())).thenReturn(-1); // 设置第二个现有记录列的比较结果为-1（不大于）
    }
    // The third condition operator is 'IsNull'
    ConditionalExpression conditionalExpression3 = mock(ConditionalExpression.class); // 模拟第三个条件表达式
    Column<?> conditionalExpressionColumn3 = mock(Column.class); // 模拟第三个条件表达式的列对象
    when(conditionalExpressionColumn3.getName()).thenReturn(C3); // 设置第三个条件列的名称为C3
    doReturn(conditionalExpressionColumn3).when(conditionalExpression3).getColumn(); // 设置第三个条件表达式的列
    when(conditionalExpression3.getOperator()).thenReturn(Operator.IS_NULL); // 设置第三个条件表达式的操作符为IS_NULL
    if (isCondition3Satisfied) { // 如果第三个条件应该满足
      when(existingRecordColumn3.hasNullValue()).thenReturn(true); // 设置第三个现有记录列为空值
    } else { // 否则第三个条件不应该满足
      when(existingRecordColumn3.hasNullValue()).thenReturn(false); // 设置第三个现有记录列非空
    }
    // Assert on a Put operation with PutIf and Delete operation with DeleteIf
    for (Mutation mutation : // 遍历准备好的变更操作
        prepareMutationOperations( // 准备变更操作
            ImmutableList.of( // 创建包含三个条件表达式的不可变列表
                conditionalExpression1, conditionalExpression2, conditionalExpression3))) { // 三个条件表达式
      boolean areAllConditionsSatisfied = // 计算是否所有条件都满足
          isCondition1Satisfied && isCondition2Satisfied && isCondition3Satisfied; // 三个条件满足状态的逻辑与
      if (areAllConditionsSatisfied) { // 如果所有条件都满足
        Assertions.assertThatCode(() -> validateConditionIsSatisfied(mutation, existingRecord)) // 验证调用不抛出异常
            .doesNotThrowAnyException(); // 断言不抛出任何异常
      } else { // 否则至少有一个条件不满足
        try { // 尝试执行验证
          validateConditionIsSatisfied(mutation, existingRecord); // 调用验证方法
        } catch (Exception e) { // 捕获异常
          assertThat(e).isInstanceOf(UnsatisfiedConditionException.class); // 断言异常类型为UnsatisfiedConditionException
          if (!isCondition1Satisfied) { // 如果第一个条件不满足
            assertThat(e.getMessage()).contains(C1).doesNotContain(C2, C3); // 断言异常消息包含C1但不包含C2和C3
          } else if (!isCondition2Satisfied) { // 否则如果第二个条件不满足
            assertThat(e.getMessage()).contains(C2).doesNotContain(C1, C3); // 断言异常消息包含C2但不包含C1和C3
          } else if (!isCondition3Satisfied) { // 否则如果第三个条件不满足
            assertThat(e.getMessage()).contains(C3).doesNotContain(C1, C2); // 断言异常消息包含C3但不包含C1和C2
          }
        }
      }
    }
  }

  private List<Mutation> prepareMutationOperations( // 私有辅助方法：准备变更操作列表
      List<ConditionalExpression> conditionalExpressions) { // 条件表达式列表参数
    Put put = mock(Put.class); // 模拟Put操作对象
    PutIf putIf = ConditionBuilder.putIf(conditionalExpressions); // 使用条件构建器创建PutIf条件
    when(put.getCondition()).thenReturn(Optional.of(putIf)); // 设置Put操作的条件为PutIf
    Delete delete = mock(Delete.class); // 模拟Delete操作对象
    DeleteIf deleteIf = ConditionBuilder.deleteIf(conditionalExpressions); // 使用条件构建器创建DeleteIf条件
    when(delete.getCondition()).thenReturn(Optional.of(deleteIf)); // 设置Delete操作的条件为DeleteIf
    return ImmutableList.of(put, delete); // 返回包含Put和Delete操作的不可变列表
  }

  private void validateConditionIsSatisfied(Mutation mutation, TransactionResult existingRecord) // 私有辅助方法：验证条件是否满足
      throws UnsatisfiedConditionException { // 声明可能抛出条件不满足异常
    if (mutation instanceof Put) { // 如果变更操作是Put类型
      validator.checkIfConditionIsSatisfied((Put) mutation, existingRecord, TRANSACTION_ID); // 调用验证器的Put条件检查方法
    } else { // 否则变更操作是Delete类型
      validator.checkIfConditionIsSatisfied((Delete) mutation, existingRecord, TRANSACTION_ID); // 调用验证器的Delete条件检查方法
    }
  }
}