package com.scalar.db.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

public class BigIntValueTest { // BigIntValue类的单元测试类，用于测试BigIntValue值对象的各种行为和边界条件
  private static final String ANY_NAME = "name"; // 测试用的常量名称，用于创建BigIntValue实例
  private static final String ANOTHER_NAME = "another_name"; // 另一个测试用的常量名称，用于测试不同名称的相等性比较

  @Test
  public void get_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试get()方法：当构造函数传入正确值时，应该返回设置的值
    // Arrange
    long expected = BigIntValue.MAX_VALUE; // 期望值为BigIntValue的最大值，用于测试边界情况
    BigIntValue value = new BigIntValue(ANY_NAME, expected); // 创建BigIntValue实例，传入名称和期望值

    // Act
    long actual = value.get(); // 调用get()方法获取实际值

    // Assert
    assertThat(expected).isEqualTo(actual); // 断言期望值等于实际值，验证get()方法的正确性
  }

  @Test
  public void getAsLong_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试getAsLong()方法：当构造函数传入正确值时，应该返回设置的long值
    // Arrange
    long expected = BigIntValue.MAX_VALUE; // 期望值为BigIntValue的最大值
    Value<?> value = new BigIntValue(ANY_NAME, expected); // 创建BigIntValue实例，使用Value接口类型引用

    // Act
    long actual = value.getAsLong(); // 调用getAsLong()方法获取实际long值

    // Assert
    assertThat(expected).isEqualTo(actual); // 断言期望值等于实际值，验证getAsLong()方法的正确性
  }

  @Test
  public void getAsFloat_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试getAsFloat()方法：当构造函数传入正确值时，应该返回转换后的float值
    // Arrange
    long expected = BigIntValue.MAX_VALUE; // 期望值为BigIntValue的最大值
    Value<?> value = new BigIntValue(ANY_NAME, expected); // 创建BigIntValue实例

    // Act
    float actual = value.getAsFloat(); // 调用getAsFloat()方法获取实际float值

    // Assert
    assertThat((float) expected).isEqualTo(actual); // 断言期望值转换为float后等于实际值，验证类型转换的正确性
  }

  @Test
  public void getAsDouble_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试getAsDouble()方法：当构造函数传入正确值时，应该返回转换后的double值
    // Arrange
    long expected = BigIntValue.MAX_VALUE; // 期望值为BigIntValue的最大值
    Value<?> value = new BigIntValue(ANY_NAME, expected); // 创建BigIntValue实例

    // Act
    double actual = value.getAsDouble(); // 调用getAsDouble()方法获取实际double值

    // Assert
    assertThat((double) expected).isEqualTo(actual); // 断言期望值转换为double后等于实际值，验证类型转换的正确性
  }

  @Test
  public void
      getAsBoolean_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsBoolean()方法：BigIntValue不支持转换为boolean，应该抛出UnsupportedOperationException
    // Arrange
    long expected = BigIntValue.MAX_VALUE; // 期望值为BigIntValue的最大值
    Value<?> value = new BigIntValue(ANY_NAME, expected); // 创建BigIntValue实例

    // Act Assert
    assertThatThrownBy(value::getAsBoolean).isInstanceOf(UnsupportedOperationException.class); // 断言调用getAsBoolean()会抛出UnsupportedOperationException异常
  }

  @Test
  public void getAsInt_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsInt()方法：BigIntValue不支持转换为int（因为可能溢出），应该抛出UnsupportedOperationException
    // Arrange
    long expected = BigIntValue.MAX_VALUE; // 期望值为BigIntValue的最大值，超出int范围
    Value<?> value = new BigIntValue(ANY_NAME, expected); // 创建BigIntValue实例

    // Act Assert
    assertThatThrownBy(value::getAsInt).isInstanceOf(UnsupportedOperationException.class); // 断言调用getAsInt()会抛出UnsupportedOperationException异常
  }

  @Test
  public void getAsString_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsString()方法：BigIntValue不支持转换为String，应该抛出UnsupportedOperationException
    // Arrange
    long expected = BigIntValue.MAX_VALUE; // 期望值为BigIntValue的最大值
    Value<?> value = new BigIntValue(ANY_NAME, expected); // 创建BigIntValue实例

    // Act Assert
    assertThatThrownBy(value::getAsString).isInstanceOf(UnsupportedOperationException.class); // 断言调用getAsString()会抛出UnsupportedOperationException异常
  }

  @Test
  public void getAsBytes_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsBytes()方法：BigIntValue不支持转换为字节数组，应该抛出UnsupportedOperationException
    // Arrange
    long expected = BigIntValue.MAX_VALUE; // 期望值为BigIntValue的最大值
    Value<?> value = new BigIntValue(ANY_NAME, expected); // 创建BigIntValue实例

    // Act Assert
    assertThatThrownBy(value::getAsBytes).isInstanceOf(UnsupportedOperationException.class); // 断言调用getAsBytes()会抛出UnsupportedOperationException异常
  }

  @Test
  public void
      getAsByteBuffer_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsByteBuffer()方法：BigIntValue不支持转换为ByteBuffer，应该抛出UnsupportedOperationException
    // Arrange
    long expected = BigIntValue.MAX_VALUE; // 期望值为BigIntValue的最大值
    Value<?> value = new BigIntValue(ANY_NAME, expected); // 创建BigIntValue实例

    // Act Assert
    assertThatThrownBy(value::getAsByteBuffer).isInstanceOf(UnsupportedOperationException.class); // 断言调用getAsByteBuffer()会抛出UnsupportedOperationException异常
  }

  @Test
  public void equals_DifferentObjectsSameValuesGiven_ShouldReturnTrue() { // 测试equals()方法：两个不同的BigIntValue对象具有相同的名称和值时，应该返回true
    // Arrange
    long some = BigIntValue.MAX_VALUE; // 定义一个long值用于测试
    BigIntValue one = new BigIntValue(ANY_NAME, some); // 创建第一个BigIntValue对象
    BigIntValue another = new BigIntValue(ANY_NAME, some); // 创建第二个BigIntValue对象，使用相同的名称和值

    // Act
    boolean result = one.equals(another); // 调用equals()方法比较两个对象

    // Assert
    assertThat(result).isTrue(); // 断言结果为true，验证equals()方法的正确性
  }

  @Test
  public void equals_DifferentObjectsSameValuesDifferentNamesGiven_ShouldReturnFalse() { // 测试equals()方法：两个不同的BigIntValue对象具有相同的值但不同的名称时，应该返回false
    // Arrange
    long some = BigIntValue.MAX_VALUE; // 定义一个long值用于测试
    BigIntValue one = new BigIntValue(ANY_NAME, some); // 创建第一个BigIntValue对象，使用ANY_NAME
    BigIntValue another = new BigIntValue(ANOTHER_NAME, some); // 创建第二个BigIntValue对象，使用ANOTHER_NAME

    // Act
    boolean result = one.equals(another); // 调用equals()方法比较两个对象

    // Assert
    assertThat(result).isFalse(); // 断言结果为false，因为名称不同，验证equals()方法考虑名称的比较
  }

  @Test
  public void equals_SameObjectsGiven_ShouldReturnTrue() { // 测试equals()方法：同一个对象与自身比较时，应该返回true
    // Arrange
    long some = BigIntValue.MAX_VALUE; // 定义一个long值用于测试
    BigIntValue value = new BigIntValue(ANY_NAME, some); // 创建BigIntValue对象

    // Act
    @SuppressWarnings("SelfEquals")
    boolean result = value.equals(value); // 调用equals()方法比较对象与自身，使用SuppressWarnings忽略自比较警告

    // Assert
    assertThat(result).isTrue(); // 断言结果为true，验证对象的反射性
  }

  @Test
  public void equals_DifferentObjectsDifferentValuesGiven_ShouldReturnFalse() { // 测试equals()方法：两个不同的BigIntValue对象具有不同的值时，应该返回false
    // Arrange
    long one = BigIntValue.MAX_VALUE; // 定义第一个long值
    long another = BigIntValue.MAX_VALUE - 1; // 定义第二个long值，比第一个小1
    BigIntValue oneValue = new BigIntValue(ANY_NAME, one); // 创建第一个BigIntValue对象
    BigIntValue anotherValue = new BigIntValue(ANY_NAME, another); // 创建第二个BigIntValue对象

    // Act
    boolean result = oneValue.equals(anotherValue); // 调用equals()方法比较两个对象

    // Assert
    assertThat(result).isFalse(); // 断言结果为false，因为值不同，验证equals()方法考虑值的比较
  }

  @Test
  public void equals_DifferentTypesSameValuesGiven_ShouldReturnFalse() { // 测试equals()方法：不同类型的Value对象（BigIntValue和IntValue）即使值相同也应该返回false
    // Arrange
    int some = Integer.MAX_VALUE; // 定义一个int值
    BigIntValue one = new BigIntValue(ANY_NAME, some); // 创建BigIntValue对象
    IntValue another = new IntValue(ANY_NAME, some); // 创建IntValue对象，使用相同的名称和值

    // Act
    @SuppressWarnings("EqualsIncompatibleType")
    boolean result = one.equals(another); // 调用equals()方法比较不同类型的对象，使用SuppressWarnings忽略类型不兼容警告

    // Assert
    assertThat(result).isFalse(); // 断言结果为false，因为类型不同，验证equals()方法考虑类型的比较
  }

  @Test
  public void compareTo_ThisBiggerThanGiven_ShouldReturnPositive() { // 测试compareTo()方法：当当前对象的值大于给定对象的值时，应该返回正数
    // Arrange
    long one = BigIntValue.MAX_VALUE; // 定义第一个long值为最大值
    long another = BigIntValue.MAX_VALUE - 1; // 定义第二个long值，比第一个小1
    BigIntValue oneValue = new BigIntValue(ANY_NAME, one); // 创建第一个BigIntValue对象
    BigIntValue anotherValue = new BigIntValue(ANY_NAME, another); // 创建第二个BigIntValue对象

    // Act
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo()方法比较两个对象

    // Assert
    assertThat(actual > 0).isTrue(); // 断言返回值大于0，验证compareTo()方法的正确性
  }

  @Test
  public void compareTo_ThisEqualsToGiven_ShouldReturnZero() { // 测试compareTo()方法：当当前对象的值等于给定对象的值时，应该返回0
    // Arrange
    long one = BigIntValue.MAX_VALUE; // 定义第一个long值为最大值
    long another = BigIntValue.MAX_VALUE; // 定义第二个long值，与第一个相同
    BigIntValue oneValue = new BigIntValue(ANY_NAME, one); // 创建第一个BigIntValue对象
    BigIntValue anotherValue = new BigIntValue(ANY_NAME, another); // 创建第二个BigIntValue对象

    // Act
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo()方法比较两个对象

    // Assert
    assertThat(actual == 0).isTrue(); // 断言返回值等于0，验证compareTo()方法的正确性
  }

  @Test
  public void compareTo_ThisSmallerThanGiven_ShouldReturnNegative() { // 测试compareTo()方法：当当前对象的值小于给定对象的值时，应该返回负数
    // Arrange
    long one = BigIntValue.MAX_VALUE - 1; // 定义第一个long值，比最大值小1
    long another = BigIntValue.MAX_VALUE; // 定义第二个long值为最大值
    BigIntValue oneValue = new BigIntValue(ANY_NAME, one); // 创建第一个BigIntValue对象
    BigIntValue anotherValue = new BigIntValue(ANY_NAME, another); // 创建第二个BigIntValue对象

    // Act
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo()方法比较两个对象

    // Assert
    assertThat(actual < 0).isTrue(); // 断言返回值小于0，验证compareTo()方法的正确性
  }

  @Test
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试构造函数：当传入null作为名称时，应该抛出NullPointerException
    // Act Assert
    assertThatThrownBy(() -> new BigIntValue(null, 0)).isInstanceOf(NullPointerException.class); // 断言调用构造函数传入null会抛出NullPointerException异常
  }

  @Test
  public void constructor_NumberOverMaxValueGiven_ShouldThrowIllegalArgumentException() { // 测试构造函数：当传入超过BigIntValue.MAX_VALUE的值时，应该抛出IllegalArgumentException
    // Act Assert
    assertThatThrownBy(() -> new BigIntValue(ANY_NAME, BigIntValue.MAX_VALUE + 1)) // 断言调用构造函数传入超过最大值的数会抛出IllegalArgumentException异常
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void constructor_NumberUnderMinValueGiven_ShouldThrowIllegalArgumentException() { // 测试构造函数：当传入小于BigIntValue.MIN_VALUE的值时，应该抛出IllegalArgumentException
    // Act Assert
    assertThatThrownBy(() -> new BigIntValue(ANY_NAME, BigIntValue.MIN_VALUE - 1)) // 断言调用构造函数传入小于最小值的数会抛出IllegalArgumentException异常
        .isInstanceOf(IllegalArgumentException.class);
  }
}
