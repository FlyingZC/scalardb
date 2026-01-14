package com.scalar.db.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

public class DoubleValueTest { // DoubleValue单元测试类，用于测试DoubleValue类的各种功能，包括构造函数、get方法、类型转换方法、equals方法、compareTo方法以及异常处理
  private static final String ANY_NAME = "name"; // 测试用的列名常量，用于创建DoubleValue实例
  private static final String ANOTHER_NAME = "another_name"; // 测试用的另一个列名常量，用于测试不同列名的场景

  @Test
  public void get_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试get方法：当构造函数传入正确的值时，应该返回设置的值
    // Arrange
    double expected = Double.MAX_VALUE; // 准备测试数据：期望的double值为Double最大值
    DoubleValue value = new DoubleValue(ANY_NAME, expected); // 创建DoubleValue实例，传入列名和期望值

    // Act
    double actual = value.get(); // 调用get方法获取实际值

    // Assert
    assertThat(expected).isEqualTo(actual); // 验证期望值与实际值相等
  }

  @Test
  public void getAsDouble_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试getAsDouble方法：当构造函数传入正确的值时，应该返回设置的double值
    // Arrange
    double expected = Double.MAX_VALUE; // 准备测试数据：期望的double值为Double最大值
    Value<?> value = new DoubleValue(ANY_NAME, expected); // 创建Value接口类型的DoubleValue实例，测试多态场景

    // Act
    double actual = value.getAsDouble(); // 调用getAsDouble方法获取实际值

    // Assert
    assertThat(expected).isEqualTo(actual); // 验证期望值与实际值相等
  }

  @Test
  public void
      getAsBoolean_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsBoolean方法：当DoubleValue调用getAsBoolean时，应该抛出UnsupportedOperationException异常
    // Arrange
    double expected = Double.MAX_VALUE; // 准备测试数据：期望的double值为Double最大值
    Value<?> value = new DoubleValue(ANY_NAME, expected); // 创建Value接口类型的DoubleValue实例

    // Act Assert
    assertThatThrownBy(value::getAsBoolean).isInstanceOf(UnsupportedOperationException.class); // 验证调用getAsBoolean方法会抛出UnsupportedOperationException异常
  }

  @Test
  public void getAsInt_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsInt方法：当BooleanValue调用getAsInt时，应该抛出UnsupportedOperationException异常（注意：这里使用的是BooleanValue，可能是测试代码的错误，但保持原样）
    // Arrange
    boolean expected = Boolean.TRUE; // 准备测试数据：期望的boolean值为true
    Value<?> value = new BooleanValue(ANY_NAME, expected); // 创建Value接口类型的BooleanValue实例

    // Act Assert
    assertThatThrownBy(value::getAsInt).isInstanceOf(UnsupportedOperationException.class); // 验证调用getAsInt方法会抛出UnsupportedOperationException异常
  }

  @Test
  public void getAsLong_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsLong方法：当DoubleValue调用getAsLong时，应该抛出UnsupportedOperationException异常
    // Arrange
    double expected = Double.MAX_VALUE; // 准备测试数据：期望的double值为Double最大值
    Value<?> value = new DoubleValue(ANY_NAME, expected); // 创建Value接口类型的DoubleValue实例

    // Act Assert
    assertThatThrownBy(value::getAsLong).isInstanceOf(UnsupportedOperationException.class); // 验证调用getAsLong方法会抛出UnsupportedOperationException异常
  }

  @Test
  public void getAsFloat_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsFloat方法：当DoubleValue调用getAsFloat时，应该抛出UnsupportedOperationException异常
    // Arrange
    double expected = Double.MAX_VALUE; // 准备测试数据：期望的double值为Double最大值
    Value<?> value = new DoubleValue(ANY_NAME, expected); // 创建Value接口类型的DoubleValue实例

    // Act Assert
    assertThatThrownBy(value::getAsFloat).isInstanceOf(UnsupportedOperationException.class); // 验证调用getAsFloat方法会抛出UnsupportedOperationException异常
  }

  @Test
  public void getAsString_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsString方法：当BooleanValue调用getAsString时，应该抛出UnsupportedOperationException异常（注意：这里使用的是BooleanValue，可能是测试代码的错误，但保持原样）
    // Arrange
    boolean expected = Boolean.TRUE; // 准备测试数据：期望的boolean值为true
    Value<?> value = new BooleanValue(ANY_NAME, expected); // 创建Value接口类型的BooleanValue实例

    // Act Assert
    assertThatThrownBy(value::getAsString).isInstanceOf(UnsupportedOperationException.class); // 验证调用getAsString方法会抛出UnsupportedOperationException异常
  }

  @Test
  public void getAsBytes_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsBytes方法：当DoubleValue调用getAsBytes时，应该抛出UnsupportedOperationException异常
    // Arrange
    double expected = Double.MAX_VALUE; // 准备测试数据：期望的double值为Double最大值
    Value<?> value = new DoubleValue(ANY_NAME, expected); // 创建Value接口类型的DoubleValue实例

    // Act Assert
    assertThatThrownBy(value::getAsBytes).isInstanceOf(UnsupportedOperationException.class); // 验证调用getAsBytes方法会抛出UnsupportedOperationException异常
  }

  @Test
  public void
      getAsByteBuffer_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsByteBuffer方法：当DoubleValue调用getAsByteBuffer时，应该抛出UnsupportedOperationException异常
    // Arrange
    double expected = Double.MAX_VALUE; // 准备测试数据：期望的double值为Double最大值
    Value<?> value = new DoubleValue(ANY_NAME, expected); // 创建Value接口类型的DoubleValue实例

    // Act Assert
    assertThatThrownBy(value::getAsByteBuffer).isInstanceOf(UnsupportedOperationException.class); // 验证调用getAsByteBuffer方法会抛出UnsupportedOperationException异常
  }

  @Test
  public void equals_DifferentObjectsSameValuesGiven_ShouldReturnTrue() { // 测试equals方法：当两个不同的DoubleValue对象具有相同的值和列名时，应该返回true
    // Arrange
    double some = Double.MAX_VALUE; // 准备测试数据：创建两个DoubleValue对象，使用相同的列名和相同的值
    DoubleValue one = new DoubleValue(ANY_NAME, some); // 创建第一个DoubleValue实例
    DoubleValue another = new DoubleValue(ANY_NAME, some); // 创建第二个DoubleValue实例

    // Act
    boolean result = one.equals(another); // 调用equals方法比较两个对象

    // Assert
    assertThat(result).isTrue(); // 验证结果为true
  }

  @Test
  public void equals_DifferentObjectsSameValuesDifferentNamesGiven_ShouldReturnFalse() { // 测试equals方法：当两个不同的DoubleValue对象具有相同的值但不同的列名时，应该返回false
    // Arrange
    double some = Double.MAX_VALUE; // 准备测试数据：创建两个DoubleValue对象，使用不同的列名但相同的值
    DoubleValue one = new DoubleValue(ANY_NAME, some); // 创建第一个DoubleValue实例，列名为"name"
    DoubleValue another = new DoubleValue(ANOTHER_NAME, some); // 创建第二个DoubleValue实例，列名为"another_name"

    // Act
    boolean result = one.equals(another); // 调用equals方法比较两个对象

    // Assert
    assertThat(result).isFalse(); // 验证结果为false
  }

  @Test
  public void equals_SameObjectsGiven_ShouldReturnTrue() { // 测试equals方法：当对象与自身比较时，应该返回true
    // Arrange
    double some = Double.MAX_VALUE; // 准备测试数据：创建一个DoubleValue对象
    DoubleValue value = new DoubleValue(ANY_NAME, some); // 创建DoubleValue实例

    // Act
    @SuppressWarnings("SelfEquals")
    boolean result = value.equals(value); // 调用equals方法比较对象与自身

    // Assert
    assertThat(result).isTrue(); // 验证结果为true
  }

  @Test
  public void equals_DifferentObjectsDifferentValuesGiven_ShouldReturnFalse() { // 测试equals方法：当两个不同的DoubleValue对象具有不同的值时，应该返回false
    // Arrange
    double one = Double.MAX_VALUE; // 准备测试数据：创建两个DoubleValue对象，使用相同的列名但不同的值
    double another = Double.MAX_VALUE / 2.0; // 第二个值为Double最大值的一半
    DoubleValue oneValue = new DoubleValue(ANY_NAME, one); // 创建第一个DoubleValue实例
    DoubleValue anotherValue = new DoubleValue(ANY_NAME, another); // 创建第二个DoubleValue实例

    // Act
    boolean result = oneValue.equals(anotherValue); // 调用equals方法比较两个对象

    // Assert
    assertThat(result).isFalse(); // 验证结果为false
  }

  @Test
  public void equals_DifferentTypesSameValuesGiven_ShouldReturnFalse() { // 测试equals方法：当不同类型的Value对象（DoubleValue和FloatValue）具有相同的数值时，应该返回false
    // Arrange
    double some = 1.0; // 准备测试数据：创建一个DoubleValue和一个FloatValue对象，使用相同的列名和相同的数值
    DoubleValue oneValue = new DoubleValue(ANY_NAME, some); // 创建DoubleValue实例
    FloatValue anotherValue = new FloatValue(ANY_NAME, (float) some); // 创建FloatValue实例，将double值转换为float

    // Act
    @SuppressWarnings("EqualsIncompatibleType")
    boolean result = oneValue.equals(anotherValue); // 调用equals方法比较不同类型的对象

    // Assert
    assertThat(result).isFalse(); // 验证结果为false，因为类型不同
  }

  @Test
  public void compareTo_ThisBiggerThanGiven_ShouldReturnPositive() { // 测试compareTo方法：当当前对象的值大于给定对象的值时，应该返回正数
    // Arrange
    double one = Double.MAX_VALUE; // 准备测试数据：创建两个DoubleValue对象，当前对象的值大于给定对象的值
    double another = Double.MAX_VALUE / 2.0; // 给定对象的值为Double最大值的一半
    DoubleValue oneValue = new DoubleValue(ANY_NAME, one); // 创建当前DoubleValue实例
    DoubleValue anotherValue = new DoubleValue(ANY_NAME, another); // 创建给定的DoubleValue实例

    // Act
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo方法比较两个对象

    // Assert
    assertThat(actual > 0).isTrue(); // 验证结果大于0
  }

  @Test
  public void compareTo_ThisEqualsToGiven_ShouldReturnZero() { // 测试compareTo方法：当当前对象的值等于给定对象的值时，应该返回0
    // Arrange
    double one = Double.MAX_VALUE; // 准备测试数据：创建两个DoubleValue对象，两个对象的值相等
    double another = Double.MAX_VALUE; // 给定对象的值与当前对象的值相同
    DoubleValue oneValue = new DoubleValue(ANY_NAME, one); // 创建当前DoubleValue实例
    DoubleValue anotherValue = new DoubleValue(ANY_NAME, another); // 创建给定的DoubleValue实例

    // Act
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo方法比较两个对象

    // Assert
    assertThat(actual == 0).isTrue(); // 验证结果等于0
  }

  @Test
  public void compareTo_ThisSmallerThanGiven_ShouldReturnNegative() { // 测试compareTo方法：当当前对象的值小于给定对象的值时，应该返回负数
    // Arrange
    double one = Double.MAX_VALUE / 2.0; // 准备测试数据：创建两个DoubleValue对象，当前对象的值小于给定对象的值
    double another = Double.MAX_VALUE; // 给定对象的值为Double最大值
    DoubleValue oneValue = new DoubleValue(ANY_NAME, one); // 创建当前DoubleValue实例
    DoubleValue anotherValue = new DoubleValue(ANY_NAME, another); // 创建给定的DoubleValue实例

    // Act
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo方法比较两个对象

    // Assert
    assertThat(actual < 0).isTrue(); // 验证结果小于0
  }

  @Test
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试构造函数：当传入null作为列名时，应该抛出NullPointerException异常
    // Act Assert
    assertThatThrownBy(() -> new DoubleValue(null, 1.0)).isInstanceOf(NullPointerException.class); // 验证使用null列名创建DoubleValue实例会抛出NullPointerException异常
  }
}