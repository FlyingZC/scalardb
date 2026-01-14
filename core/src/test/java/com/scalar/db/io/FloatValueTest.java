package com.scalar.db.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

public class FloatValueTest { // FloatValue类的单元测试类，用于测试FloatValue类型值的各种行为，包括获取值、类型转换、相等性比较和排序比较等功能
  private static final String ANY_NAME = "name"; // 测试用的常量字符串，表示一个列名，用于测试FloatValue对象
  private static final String ANOTHER_NAME = "another_name"; // 测试用的常量字符串，表示另一个列名，用于测试不同名称的FloatValue对象

  @Test
  public void get_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证通过构造函数设置的正确值能否通过get()方法正确返回
    // Arrange
    float expected = Float.MAX_VALUE; // 准备测试数据：设置期望值为float类型的最大值
    FloatValue value = new FloatValue(ANY_NAME, expected); // 准备测试对象：创建一个FloatValue实例，传入列名和期望值

    // Act
    float actual = value.get(); // 执行操作：调用get()方法获取实际的float值

    // Assert
    assertThat(expected).isEqualTo(actual); // 断言验证：验证期望值与实际值相等
  }

  @Test
  public void getAsFloat_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证getAsFloat()方法能否正确返回构造函数中设置的float值
    // Arrange
    float expected = Float.MAX_VALUE; // 准备测试数据：设置期望值为float类型的最大值
    Value<?> value = new FloatValue(ANY_NAME, expected); // 准备测试对象：以Value<?>接口类型创建FloatValue实例，测试多态行为

    // Act
    float actual = value.getAsFloat(); // 执行操作：调用getAsFloat()方法获取实际的float值

    // Assert
    assertThat(expected).isEqualTo(actual); // 断言验证：验证期望值与实际值相等
  }

  @Test
  public void getAsDouble_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证getAsDouble()方法能否将float值正确转换为double值返回
    // Arrange
    float expected = Float.MAX_VALUE; // 准备测试数据：设置期望值为float类型的最大值
    Value<?> value = new FloatValue(ANY_NAME, expected); // 准备测试对象：以Value<?>接口类型创建FloatValue实例

    // Act
    double actual = value.getAsDouble(); // 执行操作：调用getAsDouble()方法获取转换后的double值

    // Assert
    assertThat((double) expected).isEqualTo(actual); // 断言验证：验证将float期望值强转为double后与实际值相等
  }

  @Test
  public void
      getAsBoolean_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试方法：验证尝试将float值转换为boolean值时是否抛出不支持操作异常
    // Arrange
    float expected = Float.MAX_VALUE; // 准备测试数据：设置期望值为float类型的最大值
    Value<?> value = new FloatValue(ANY_NAME, expected); // 准备测试对象：创建FloatValue实例

    // Act Assert
    assertThatThrownBy(value::getAsBoolean).isInstanceOf(UnsupportedOperationException.class); // 执行并断言：验证调用getAsBoolean()方法会抛出UnsupportedOperationException异常
  }

  @Test
  public void getAsInt_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试方法：验证尝试将float值转换为int值时是否抛出不支持操作异常
    // Arrange
    float expected = Float.MAX_VALUE; // 准备测试数据：设置期望值为float类型的最大值
    Value<?> value = new FloatValue(ANY_NAME, expected); // 准备测试对象：创建FloatValue实例

    // Act Assert
    assertThatThrownBy(value::getAsInt).isInstanceOf(UnsupportedOperationException.class); // 执行并断言：验证调用getAsInt()方法会抛出UnsupportedOperationException异常
  }

  @Test
  public void getAsLong_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试方法：验证尝试将float值转换为long值时是否抛出不支持操作异常
    // Arrange
    float expected = Float.MAX_VALUE; // 准备测试数据：设置期望值为float类型的最大值
    Value<?> value = new FloatValue(ANY_NAME, expected); // 准备测试对象：创建FloatValue实例

    // Act Assert
    assertThatThrownBy(value::getAsLong).isInstanceOf(UnsupportedOperationException.class); // 执行并断言：验证调用getAsLong()方法会抛出UnsupportedOperationException异常
  }

  @Test
  public void getAsString_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试方法：验证尝试将float值转换为String值时是否抛出不支持操作异常
    // Arrange
    float expected = Float.MAX_VALUE; // 准备测试数据：设置期望值为float类型的最大值
    Value<?> value = new FloatValue(ANY_NAME, expected); // 准备测试对象：创建FloatValue实例

    // Act Assert
    assertThatThrownBy(value::getAsString).isInstanceOf(UnsupportedOperationException.class); // 执行并断言：验证调用getAsString()方法会抛出UnsupportedOperationException异常
  }

  @Test
  public void getAsBytes_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试方法：验证尝试将float值转换为byte数组时是否抛出不支持操作异常
    // Arrange
    float expected = Float.MAX_VALUE; // 准备测试数据：设置期望值为float类型的最大值
    Value<?> value = new FloatValue(ANY_NAME, expected); // 准备测试对象：创建FloatValue实例

    // Act Assert
    assertThatThrownBy(value::getAsBytes).isInstanceOf(UnsupportedOperationException.class); // 执行并断言：验证调用getAsBytes()方法会抛出UnsupportedOperationException异常
  }

  @Test
  public void
      getAsByteBuffer_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试方法：验证尝试将float值转换为ByteBuffer时是否抛出不支持操作异常
    // Arrange
    float expected = Float.MAX_VALUE; // 准备测试数据：设置期望值为float类型的最大值
    Value<?> value = new FloatValue(ANY_NAME, expected); // 准备测试对象：创建FloatValue实例

    // Act Assert
    assertThatThrownBy(value::getAsByteBuffer).isInstanceOf(UnsupportedOperationException.class); // 执行并断言：验证调用getAsByteBuffer()方法会抛出UnsupportedOperationException异常
  }

  @Test
  public void equals_DifferentObjectsSameValuesGiven_ShouldReturnTrue() { // 测试方法：验证两个不同对象具有相同值和名称时，equals()方法应返回true
    // Arrange
    float some = Float.MAX_VALUE; // 准备测试数据：设置一个float值
    FloatValue one = new FloatValue(ANY_NAME, some); // 准备测试对象：创建第一个FloatValue对象
    FloatValue another = new FloatValue(ANY_NAME, some); // 准备测试对象：创建第二个FloatValue对象，使用相同的名称和值

    // Act
    boolean result = one.equals(another); // 执行操作：调用equals()方法比较两个对象

    // Assert
    assertThat(result).isTrue(); // 断言验证：验证equals()方法返回true
  }

  @Test
  public void equals_DifferentObjectsSameValuesDifferentNamesGiven_ShouldReturnFalse() { // 测试方法：验证两个不同对象具有相同值但不同名称时，equals()方法应返回false
    // Arrange
    float some = Float.MAX_VALUE; // 准备测试数据：设置一个float值
    FloatValue one = new FloatValue(ANY_NAME, some); // 准备测试对象：创建第一个FloatValue对象，使用ANY_NAME
    FloatValue another = new FloatValue(ANOTHER_NAME, some); // 准备测试对象：创建第二个FloatValue对象，使用ANOTHER_NAME

    // Act
    boolean result = one.equals(another); // 执行操作：调用equals()方法比较两个对象

    // Assert
    assertThat(result).isFalse(); // 断言验证：验证equals()方法返回false，因为名称不同
  }

  @Test
  public void equals_SameObjectsGiven_ShouldReturnTrue() { // 测试方法：验证对象与自身比较时，equals()方法应返回true
    // Arrange
    float some = Float.MAX_VALUE; // 准备测试数据：设置一个float值
    FloatValue value = new FloatValue(ANY_NAME, some); // 准备测试对象：创建一个FloatValue对象

    // Act
    @SuppressWarnings("SelfEquals")
    boolean result = value.equals(value); // 执行操作：调用equals()方法让对象与自身比较，使用注解抑制自我比较的警告

    // Assert
    assertThat(result).isTrue(); // 断言验证：验证equals()方法返回true
  }

  @Test
  public void equals_DifferentObjectsDifferentValuesGiven_ShouldReturnFalse() { // 测试方法：验证两个不同对象具有不同值时，equals()方法应返回false
    // Arrange
    float one = Float.MAX_VALUE; // 准备测试数据：设置第一个float值为最大值
    float another = Float.MAX_VALUE / 2.0f; // 准备测试数据：设置第二个float值为最大值的一半
    FloatValue oneValue = new FloatValue(ANY_NAME, one); // 准备测试对象：创建第一个FloatValue对象
    FloatValue anotherValue = new FloatValue(ANY_NAME, another); // 准备测试对象：创建第二个FloatValue对象

    // Act
    boolean result = oneValue.equals(anotherValue); // 执行操作：调用equals()方法比较两个对象

    // Assert
    assertThat(result).isFalse(); // 断言验证：验证equals()方法返回false，因为值不同
  }

  @Test
  public void equals_DifferentTypesSameValuesGiven_ShouldReturnFalse() { // 测试方法：验证不同类型（FloatValue和DoubleValue）的对象即使值相同，equals()方法也应返回false
    // Arrange
    float some = Float.MAX_VALUE; // 准备测试数据：设置一个float值
    FloatValue oneValue = new FloatValue(ANY_NAME, some); // 准备测试对象：创建FloatValue对象
    DoubleValue anotherValue = new DoubleValue(ANY_NAME, some); // 准备测试对象：创建DoubleValue对象，传入相同的值

    // Act
    @SuppressWarnings("EqualsIncompatibleType")
    boolean result = oneValue.equals(anotherValue); // 执行操作：调用equals()方法比较不同类型的对象，使用注解抑制类型不兼容的警告

    // Assert
    assertThat(result).isFalse(); // 断言验证：验证equals()方法返回false，因为类型不同
  }

  @Test
  public void compareTo_ThisBiggerThanGiven_ShouldReturnPositive() { // 测试方法：验证当前对象值大于给定对象值时，compareTo()方法应返回正数
    // Arrange
    float one = Float.MAX_VALUE; // 准备测试数据：设置第一个float值为最大值
    float another = Float.MAX_VALUE / 2.0f; // 准备测试数据：设置第二个float值为最大值的一半
    FloatValue oneValue = new FloatValue(ANY_NAME, one); // 准备测试对象：创建第一个FloatValue对象，值为最大值
    FloatValue anotherValue = new FloatValue(ANY_NAME, another); // 准备测试对象：创建第二个FloatValue对象，值为最大值的一半

    // Act
    int actual = oneValue.compareTo(anotherValue); // 执行操作：调用compareTo()方法比较两个对象

    // Assert
    assertThat(actual > 0).isTrue(); // 断言验证：验证compareTo()方法返回正数，表示当前对象大于给定对象
  }

  @Test
  public void compareTo_ThisEqualsToGiven_ShouldReturnZero() { // 测试方法：验证当前对象值等于给定对象值时，compareTo()方法应返回0
    // Arrange
    float one = Float.MAX_VALUE; // 准备测试数据：设置第一个float值为最大值
    float another = Float.MAX_VALUE; // 准备测试数据：设置第二个float值也为最大值
    FloatValue oneValue = new FloatValue(ANY_NAME, one); // 准备测试对象：创建第一个FloatValue对象
    FloatValue anotherValue = new FloatValue(ANY_NAME, another); // 准备测试对象：创建第二个FloatValue对象，值相同

    // Act
    int actual = oneValue.compareTo(anotherValue); // 执行操作：调用compareTo()方法比较两个对象

    // Assert
    assertThat(actual == 0).isTrue(); // 断言验证：验证compareTo()方法返回0，表示两个对象相等
  }

  @Test
  public void compareTo_ThisSmallerThanGiven_ShouldReturnNegative() { // 测试方法：验证当前对象值小于给定对象值时，compareTo()方法应返回负数
    // Arrange
    float one = Float.MAX_VALUE / 2.0f; // 准备测试数据：设置第一个float值为最大值的一半
    float another = Float.MAX_VALUE; // 准备测试数据：设置第二个float值为最大值
    FloatValue oneValue = new FloatValue(ANY_NAME, one); // 准备测试对象：创建第一个FloatValue对象，值为最大值的一半
    FloatValue anotherValue = new FloatValue(ANY_NAME, another); // 准备测试对象：创建第二个FloatValue对象，值为最大值

    // Act
    int actual = oneValue.compareTo(anotherValue); // 执行操作：调用compareTo()方法比较两个对象

    // Assert
    assertThat(actual < 0).isTrue(); // 断言验证：验证compareTo()方法返回负数，表示当前对象小于给定对象
  }

  @Test
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试方法：验证构造函数传入null作为列名时，是否抛出NullPointerException异常
    // Act Assert
    assertThatThrownBy(() -> new FloatValue(null, 1.0f)).isInstanceOf(NullPointerException.class); // 执行并断言：验证使用null列名创建FloatValue对象时会抛出NullPointerException异常
  }
}