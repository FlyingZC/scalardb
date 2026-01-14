package com.scalar.db.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.scalar.db.api.ConditionalExpression.Operator;
import com.scalar.db.io.TextColumn;
import org.junit.jupiter.api.Test;

public class LikeExpressionTest { // LikeExpression测试类，用于验证LIKE表达式的构造和参数验证逻辑
  @Test
  public void constructor_ProperArgsGiven_ShouldConstructProperly() { // 测试方法：验证在给定正确参数时，LikeExpression构造函数能够正确创建对象
    // Arrange // 准备阶段：本测试无需额外准备，直接在Act阶段创建对象

    // Act // 执行阶段：创建多个LikeExpression对象，测试不同的操作符和转义字符组合
    LikeExpression actual1 = new LikeExpression(TextColumn.of("col1", "%text"), Operator.LIKE); // 创建LIKE表达式，使用默认转义符反斜杠，模式为"%text"（包含百分号通配符）
    LikeExpression actual2 =
        new LikeExpression(TextColumn.of("col1", "+%text"), Operator.LIKE, "+"); // 创建LIKE表达式，指定转义符为加号，模式为"+%text"（转义后的百分号）
    LikeExpression actual3 = new LikeExpression(TextColumn.of("col1", "%text"), Operator.NOT_LIKE); // 创建NOT_LIKE表达式，使用默认转义符反斜杠
    LikeExpression actual4 =
        new LikeExpression(TextColumn.of("col1", "+%text"), Operator.NOT_LIKE, "+"); // 创建NOT_LIKE表达式，指定转义符为加号
    LikeExpression actual5 =
        new LikeExpression(TextColumn.of("col1", "++text"), Operator.LIKE, "+"); // 创建LIKE表达式，模式为"++text"（转义后的转义符，表示字面量加号）
    LikeExpression actual6 =
        new LikeExpression(TextColumn.of("col1", "text++"), Operator.LIKE, "+"); // 创建LIKE表达式，模式为"text++"（以转义符结尾）

    // Assert // 断言阶段：验证创建的LikeExpression对象的各个属性是否正确
    assertThat(actual1.getColumn()).isEqualTo(TextColumn.of("col1", "%text")); // 验证actual1的列值是否为"%text"
    assertThat(actual1.getOperator()).isEqualTo(Operator.LIKE); // 验证actual1的操作符是否为LIKE
    assertThat(actual1.getEscape()).isEqualTo("\\"); // 验证actual1的转义符是否为默认的反斜杠
    assertThat(actual2.getColumn()).isEqualTo(TextColumn.of("col1", "+%text")); // 验证actual2的列值是否为"+%text"
    assertThat(actual2.getOperator()).isEqualTo(Operator.LIKE); // 验证actual2的操作符是否为LIKE
    assertThat(actual2.getEscape()).isEqualTo("+"); // 验证actual2的转义符是否为加号
    assertThat(actual3.getColumn()).isEqualTo(TextColumn.of("col1", "%text")); // 验证actual3的列值是否为"%text"
    assertThat(actual3.getOperator()).isEqualTo(Operator.NOT_LIKE); // 验证actual3的操作符是否为NOT_LIKE
    assertThat(actual3.getEscape()).isEqualTo("\\"); // 验证actual3的转义符是否为默认的反斜杠
    assertThat(actual4.getColumn()).isEqualTo(TextColumn.of("col1", "+%text")); // 验证actual4的列值是否为"+%text"
    assertThat(actual4.getOperator()).isEqualTo(Operator.NOT_LIKE); // 验证actual4的操作符是否为NOT_LIKE
    assertThat(actual4.getEscape()).isEqualTo("+"); // 验证actual4的转义符是否为加号
    assertThat(actual5.getColumn()).isEqualTo(TextColumn.of("col1", "++text")); // 验证actual5的列值是否为"++text"
    assertThat(actual5.getOperator()).isEqualTo(Operator.LIKE); // 验证actual5的操作符是否为LIKE
    assertThat(actual5.getEscape()).isEqualTo("+"); // 验证actual5的转义符是否为加号
    assertThat(actual6.getColumn()).isEqualTo(TextColumn.of("col1", "text++")); // 验证actual6的列值是否为"text++"
    assertThat(actual6.getOperator()).isEqualTo(Operator.LIKE); // 验证actual6的操作符是否为LIKE
    assertThat(actual6.getEscape()).isEqualTo("+"); // 验证actual6的转义符是否为加号
  }

  @Test
  public void constructor_IllegalOperatorGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证在给定非法操作符时，构造函数应该抛出IllegalArgumentException异常
    // Arrange // 准备阶段：本测试无需额外准备

    // Act // 执行阶段：尝试使用非法操作符创建LikeExpression对象，捕获抛出的异常
    Throwable thrown1 =
        catchThrowable(() -> new LikeExpression(TextColumn.of("col1", "%text"), Operator.EQ)); // 使用EQ操作符创建LIKE表达式，应该抛出异常
    Throwable thrown2 =
        catchThrowable(() -> new LikeExpression(TextColumn.of("col1", "+%text"), Operator.EQ, "+")); // 使用EQ操作符和自定义转义符创建LIKE表达式，应该抛出异常
    Throwable thrown3 =
        catchThrowable(
            () -> new LikeExpression(TextColumn.of("col1", "%text"), Operator.LIKE, null)); // 使用null作为转义符创建LIKE表达式，应该抛出异常
    Throwable thrown4 =
        catchThrowable(
            () -> new LikeExpression(TextColumn.of("col1", "++%text"), Operator.LIKE, "++")); // 使用多字符转义符"++"创建LIKE表达式，应该抛出异常

    // Assert // 断言阶段：验证所有测试用例都抛出了IllegalArgumentException异常
    assertThat(thrown1).isInstanceOf(IllegalArgumentException.class); // 验证thrown1是否为IllegalArgumentException类型
    assertThat(thrown2).isInstanceOf(IllegalArgumentException.class); // 验证thrown2是否为IllegalArgumentException类型
    assertThat(thrown3).isInstanceOf(IllegalArgumentException.class); // 验证thrown3是否为IllegalArgumentException类型
    assertThat(thrown4).isInstanceOf(IllegalArgumentException.class); // 验证thrown4是否为IllegalArgumentException类型
  }

  @Test
  public void constructor_IllegalLikePatternGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证在给定非法LIKE模式时，构造函数应该抛出IllegalArgumentException异常
    // Arrange // 准备阶段：本测试无需额外准备

    // Act // 执行阶段：尝试使用非法LIKE模式创建LikeExpression对象，捕获抛出的异常
    Throwable thrown1 =
        catchThrowable(() -> new LikeExpression(TextColumn.ofNull("col1"), Operator.LIKE)); // 使用null列值创建LIKE表达式，应该抛出异常
    Throwable thrown2 =
        catchThrowable(() -> new LikeExpression(TextColumn.ofNull("col1"), Operator.LIKE, "+")); // 使用null列值和自定义转义符创建LIKE表达式，应该抛出异常
    Throwable thrown3 =
        catchThrowable(
            () -> new LikeExpression(TextColumn.of("col1", "+text"), Operator.LIKE, "+")); // 使用以转义符结尾的模式"+text"创建LIKE表达式，应该抛出异常
    Throwable thrown4 =
        catchThrowable(
            () -> new LikeExpression(TextColumn.of("col1", "text+"), Operator.LIKE, "+")); // 使用以转义符结尾的模式"text+"创建LIKE表达式，应该抛出异常
    Throwable thrown5 =
        catchThrowable(
            () -> new LikeExpression(TextColumn.of("col1", "+++text"), Operator.LIKE, "+")); // 使用连续三个转义符的模式"+++text"创建LIKE表达式，应该抛出异常
    Throwable thrown6 =
        catchThrowable(
            () -> new LikeExpression(TextColumn.of("col1", "text+++"), Operator.LIKE, "+")); // 使用以连续三个转义符结尾的模式"text+++"创建LIKE表达式，应该抛出异常

    // Assert // 断言阶段：验证所有测试用例都抛出了IllegalArgumentException异常
    assertThat(thrown1).isInstanceOf(IllegalArgumentException.class); // 验证thrown1是否为IllegalArgumentException类型
    assertThat(thrown2).isInstanceOf(IllegalArgumentException.class); // 验证thrown2是否为IllegalArgumentException类型
    assertThat(thrown3).isInstanceOf(IllegalArgumentException.class); // 验证thrown3是否为IllegalArgumentException类型
    assertThat(thrown4).isInstanceOf(IllegalArgumentException.class); // 验证thrown4是否为IllegalArgumentException类型
    assertThat(thrown5).isInstanceOf(IllegalArgumentException.class); // 验证thrown5是否为IllegalArgumentException类型
    assertThat(thrown6).isInstanceOf(IllegalArgumentException.class); // 验证thrown6是否为IllegalArgumentException类型
  }
}