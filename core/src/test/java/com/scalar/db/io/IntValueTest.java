package com.scalar.db.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

public class IntValueTest { // IntValue测试类，用于验证IntValue类的各种行为，包括类型转换、相等性比较和排序功能
  private static final String ANY_NAME = "name"; // 测试用的常量名称，用于创建IntValue对象
  private static final String ANOTHER_NAME = "another_name"; // 另一个测试用的常量名称，用于测试不同名称的相等性

  @Test
  public void get_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试get方法：当在构造函数中设置了正确的int值时，应该返回设置的值
    // Arrange
    int expected = Integer.MAX_VALUE; // 准备测试数据：期望值为int类型的最大值
    IntValue value = new IntValue(ANY_NAME, expected); // 创建IntValue对象，传入名称和期望值

    // Act
    int actual = value.get(); // 执行操作：调用get方法获取实际值

    // Assert
    assertThat(expected).isEqualTo(actual); // 断言：期望值应该等于实际值
  }

  @Test
  public void getAsInt_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试getAsInt方法：当在构造函数中设置了正确的int值时，getAsInt应该返回设置的值
    // Arrange
    int expected = Integer.MAX_VALUE; // 准备测试数据：期望值为int类型的最大值
    Value<?> value = new IntValue(ANY_NAME, expected); // 创建IntValue对象，使用Value接口类型引用

    // Act
    int actual = value.getAsInt(); // 执行操作：调用getAsInt方法获取实际值

    // Assert
    assertThat(expected).isEqualTo(actual); // 断言：期望值应该等于实际值
  }

  @Test
  public void getAsLong_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试getAsLong方法：当在构造函数中设置了正确的int值时，getAsLong应该返回转换后的long值
    // Arrange
    int expected = Integer.MAX_VALUE; // 准备测试数据：期望值为int类型的最大值
    Value<?> value = new IntValue(ANY_NAME, expected); // 创建IntValue对象，使用Value接口类型引用

    // Act
    long actual = value.getAsLong(); // 执行操作：调用getAsLong方法获取实际值（会自动转换为long类型）

    // Assert
    assertThat(expected).isEqualTo(actual); // 断言：期望值应该等于实际值（int会自动提升为long比较）
  }

  @Test
  public void getAsFloat_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试getAsFloat方法：当在构造函数中设置了正确的int值时，getAsFloat应该返回转换后的float值
    // Arrange
    int expected = Integer.MAX_VALUE; // 准备测试数据：期望值为int类型的最大值
    Value<?> value = new IntValue(ANY_NAME, expected); // 创建IntValue对象，使用Value接口类型引用

    // Act
    float actual = value.getAsFloat(); // 执行操作：调用getAsFloat方法获取实际值（会自动转换为float类型）

    // Assert
    assertThat((float) expected).isEqualTo(actual); // 断言：期望值转换为float后应该等于实际值
  }

  @Test
  public void getAsDouble_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试getAsDouble方法：当在构造函数中设置了正确的int值时，getAsDouble应该返回转换后的double值
    // Arrange
    int expected = Integer.MAX_VALUE; // 准备测试数据：期望值为int类型的最大值
    Value<?> value = new IntValue(ANY_NAME, expected); // 创建IntValue对象，使用Value接口类型引用

    // Act
    double actual = value.getAsDouble(); // 执行操作：调用getAsDouble方法获取实际值（会自动转换为double类型）

    // Assert
    assertThat((double) expected).isEqualTo(actual); // 断言：期望值转换为double后应该等于实际值
  }

  @Test
  public void
      getAsBoolean_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsBoolean方法：IntValue不支持转换为boolean，应该抛出UnsupportedOperationException异常
    // Arrange
    int expected = Integer.MAX_VALUE; // 准备测试数据：期望值为int类型的最大值
    Value<?> value = new IntValue(ANY_NAME, expected); // 创建IntValue对象，使用Value接口类型引用

    // Act Assert
    assertThatThrownBy(value::getAsBoolean).isInstanceOf(UnsupportedOperationException.class); // 断言：调用getAsBoolean方法应该抛出UnsupportedOperationException异常
  }

  @Test
  public void getAsString_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsString方法：IntValue不支持转换为String，应该抛出UnsupportedOperationException异常
    // Arrange
    int expected = Integer.MAX_VALUE; // 准备测试数据：期望值为int类型的最大值
    Value<?> value = new IntValue(ANY_NAME, expected); // 创建IntValue对象，使用Value接口类型引用

    // Act Assert
    assertThatThrownBy(value::getAsString).isInstanceOf(UnsupportedOperationException.class); // 断言：调用getAsString方法应该抛出UnsupportedOperationException异常
  }

  @Test
  public void getAsBytes_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsBytes方法：IntValue不支持转换为字节数组，应该抛出UnsupportedOperationException异常
    // Arrange
    int expected = Integer.MAX_VALUE; // 准备测试数据：期望值为int类型的最大值
    Value<?> value = new IntValue(ANY_NAME, expected); // 创建IntValue对象，使用Value接口类型引用

    // Act Assert
    assertThatThrownBy(value::getAsBytes).isInstanceOf(UnsupportedOperationException.class); // 断言：调用getAsBytes方法应该抛出UnsupportedOperationException异常
  }

  @Test
  public void
      getAsByteBuffer_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsByteBuffer方法：IntValue不支持转换为ByteBuffer，应该抛出UnsupportedOperationException异常
    // Arrange
    int expected = Integer.MAX_VALUE; // 准备测试数据：期望值为int类型的最大值
    Value<?> value = new IntValue(ANY_NAME, expected); // 创建IntValue对象，使用Value接口类型引用

    // Act Assert
    assertThatThrownBy(value::getAsByteBuffer).isInstanceOf(UnsupportedOperationException.class); // 断言：调用getAsByteBuffer方法应该抛出UnsupportedOperationException异常
  }

  @Test
  public void equals_DifferentObjectsSameValuesGiven_ShouldReturnTrue() { // 测试equals方法：当两个不同的IntValue对象具有相同的名称和值时，应该返回true
    // Arrange
    int some = Integer.MAX_VALUE; // 准备测试数据：设置一个int值
    IntValue one = new IntValue(ANY_NAME, some); // 创建第一个IntValue对象
    IntValue another = new IntValue(ANY_NAME, some); // 创建第二个IntValue对象，使用相同的名称和值

    // Act
    boolean result = one.equals(another); // 执行操作：调用equals方法比较两个对象

    // Assert
    assertThat(result).isTrue(); // 断言：比较结果应该为true
  }

  @Test
  public void equals_DifferentObjectsSameValuesDifferentNamesGiven_ShouldReturnFalse() { // 测试equals方法：当两个不同的IntValue对象具有相同的值但不同的名称时，应该返回false
    // Arrange
    int some = Integer.MAX_VALUE; // 准备测试数据：设置一个int值
    IntValue one = new IntValue(ANY_NAME, some); // 创建第一个IntValue对象
    IntValue another = new IntValue(ANOTHER_NAME, some); // 创建第二个IntValue对象，使用不同的名称但相同的值

    // Act
    boolean result = one.equals(another); // 执行操作：调用equals方法比较两个对象

    // Assert
    assertThat(result).isFalse(); // 断言：比较结果应该为false（因为名称不同）
  }

  @Test
  public void equals_SameObjectsGiven_ShouldReturnTrue() { // 测试equals方法：当对象与自身比较时，应该返回true
    // Arrange
    int some = Integer.MAX_VALUE; // 准备测试数据：设置一个int值
    IntValue value = new IntValue(ANY_NAME, some); // 创建IntValue对象

    // Act
    @SuppressWarnings("SelfEquals")
    boolean result = value.equals(value); // 执行操作：调用equals方法将对象与自身比较，使用注解抑制自比较警告

    // Assert
    assertThat(result).isTrue(); // 断言：比较结果应该为true
  }

  @Test
  public void equals_DifferentObjectsDifferentValuesGiven_ShouldReturnFalse() { // 测试equals方法：当两个不同的IntValue对象具有不同的值时，应该返回false
    // Arrange
    int one = Integer.MAX_VALUE; // 准备测试数据：设置第一个int值
    int another = Integer.MAX_VALUE - 1; // 准备测试数据：设置第二个int值（比第一个小1）
    IntValue oneValue = new IntValue(ANY_NAME, one); // 创建第一个IntValue对象
    IntValue anotherValue = new IntValue(ANY_NAME, another); // 创建第二个IntValue对象，使用相同的名称但不同的值

    // Act
    boolean result = oneValue.equals(anotherValue); // 执行操作：调用equals方法比较两个对象

    // Assert
    assertThat(result).isFalse(); // 断言：比较结果应该为false（因为值不同）
  }

  @Test
  public void equals_DifferentTypesSameValuesGiven_ShouldReturnFalse() { // 测试equals方法：当IntValue对象与不同类型的Value对象（如BigIntValue）比较时，应该返回false
    // Arrange
    int some = Integer.MAX_VALUE; // 准备测试数据：设置一个int值
    IntValue one = new IntValue(ANY_NAME, some); // 创建IntValue对象
    BigIntValue another = new BigIntValue(ANY_NAME, some); // 创建BigIntValue对象，使用相同的名称和值

    // Act
    @SuppressWarnings("EqualsIncompatibleType")
    boolean result = one.equals(another); // 执行操作：调用equals方法比较不同类型的对象，使用注解抑制不兼容类型比较警告

    // Assert
    assertThat(result).isFalse(); // 断言：比较结果应该为false（因为类型不同）
  }

  @Test
  public void compareTo_ThisBiggerThanGiven_ShouldReturnPositive() { // 测试compareTo方法：当当前对象的值大于给定对象的值时，应该返回正数
    // Arrange
    int one = Integer.MAX_VALUE; // 准备测试数据：设置第一个int值（较大）
    int another = Integer.MAX_VALUE - 1; // 准备测试数据：设置第二个int值（较小）
    IntValue oneValue = new IntValue(ANY_NAME, one); // 创建第一个IntValue对象
    IntValue anotherValue = new IntValue(ANY_NAME, another); // 创建第二个IntValue对象

    // Act
    int actual = oneValue.compareTo(anotherValue); // 执行操作：调用compareTo方法比较两个对象

    // Assert
    assertThat(actual > 0).isTrue(); // 断言：比较结果应该大于0（表示当前对象大于给定对象）
  }

  @Test
  public void compareTo_ThisEqualsToGiven_ShouldReturnZero() { // 测试compareTo方法：当当前对象的值等于给定对象的值时，应该返回0
    // Arrange
    int one = Integer.MAX_VALUE; // 准备测试数据：设置第一个int值
    int another = Integer.MAX_VALUE; // 准备测试数据：设置第二个int值（与第一个相同）
    IntValue oneValue = new IntValue(ANY_NAME, one); // 创建第一个IntValue对象
    IntValue anotherValue = new IntValue(ANY_NAME, another); // 创建第二个IntValue对象

    // Act
    int actual = oneValue.compareTo(anotherValue); // 执行操作：调用compareTo方法比较两个对象

    // Assert
    assertThat(actual == 0).isTrue(); // 断言：比较结果应该等于0（表示两个对象相等）
  }

  @Test
  public void compareTo_ThisSmallerThanGiven_ShouldReturnNegative() { // 测试compareTo方法：当当前对象的值小于给定对象的值时，应该返回负数
    // Arrange
    int one = Integer.MAX_VALUE - 1; // 准备测试数据：设置第一个int值（较小）
    int another = Integer.MAX_VALUE; // 准备测试数据：设置第二个int值（较大）
    IntValue oneValue = new IntValue(ANY_NAME, one); // 创建第一个IntValue对象
    IntValue anotherValue = new IntValue(ANY_NAME, another); // 创建第二个IntValue对象

    // Act
    int actual = oneValue.compareTo(anotherValue); // 执行操作：调用compareTo方法比较两个对象

    // Assert
    assertThat(actual < 0).isTrue(); // 断言：比较结果应该小于0（表示当前对象小于给定对象）
  }

  @Test
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试构造函数：当传入null作为名称时，应该抛出NullPointerException异常
    // Act Assert
    assertThatThrownBy(() -> new IntValue(null, 1)).isInstanceOf(NullPointerException.class); // 断言：使用null作为名称创建IntValue对象应该抛出NullPointerException异常
  }
}