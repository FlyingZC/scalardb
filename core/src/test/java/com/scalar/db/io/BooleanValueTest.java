package com.scalar.db.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

public class BooleanValueTest { // BooleanValue单元测试类，用于测试BooleanValue值对象的各种行为，包括类型转换、相等性比较、排序比较以及异常处理
  private static final String ANY_NAME = "name"; // 测试用的列名常量，用于创建BooleanValue实例
  private static final String ANOTHER_NAME = "another_name"; // 另一个测试用的列名常量，用于测试不同列名的情况

  @Test
  public void get_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试get方法：验证构造函数中设置的布尔值能正确返回
    // Arrange
    boolean expected = Boolean.TRUE; // 期望的布尔值true，用于测试
    BooleanValue value = new BooleanValue(ANY_NAME, expected); // 创建BooleanValue实例，传入列名和期望值

    // Act
    boolean actual = value.get(); // 调用get方法获取实际的布尔值

    // Assert
    assertThat(expected).isEqualTo(actual); // 断言期望值与实际值相等
  }

  @Test
  public void getAsBoolean_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试getAsBoolean方法：验证通过Value接口获取布尔值的功能
    // Arrange
    boolean expected = Boolean.TRUE; // 期望的布尔值true
    Value<?> value = new BooleanValue(ANY_NAME, expected); // 创建BooleanValue实例，使用Value接口类型引用

    // Act
    boolean actual = value.getAsBoolean(); // 通过Value接口的getAsBoolean方法获取布尔值

    // Assert
    assertThat(expected).isEqualTo(actual); // 断言期望值与实际值相等
  }

  @Test
  public void getAsInt_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsInt方法：验证布尔值不能转换为整数，应抛出异常
    // Arrange
    boolean expected = Boolean.TRUE; // 期望的布尔值true
    Value<?> value = new BooleanValue(ANY_NAME, expected); // 创建BooleanValue实例

    // Act Assert
    assertThatThrownBy(value::getAsInt).isInstanceOf(UnsupportedOperationException.class); // 断言调用getAsInt会抛出不支持操作异常
  }

  @Test
  public void getAsLong_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsLong方法：验证布尔值不能转换为长整型，应抛出异常
    // Arrange
    boolean expected = Boolean.TRUE; // 期望的布尔值true
    Value<?> value = new BooleanValue(ANY_NAME, expected); // 创建BooleanValue实例

    // Act Assert
    assertThatThrownBy(value::getAsLong).isInstanceOf(UnsupportedOperationException.class); // 断言调用getAsLong会抛出不支持操作异常
  }

  @Test
  public void getAsFloat_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsFloat方法：验证布尔值不能转换为浮点数，应抛出异常
    // Arrange
    boolean expected = Boolean.TRUE; // 期望的布尔值true
    Value<?> value = new BooleanValue(ANY_NAME, expected); // 创建BooleanValue实例

    // Act Assert
    assertThatThrownBy(value::getAsFloat).isInstanceOf(UnsupportedOperationException.class); // 断言调用getAsFloat会抛出不支持操作异常
  }

  @Test
  public void getAsDouble_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsDouble方法：验证布尔值不能转换为双精度浮点数，应抛出异常
    // Arrange
    boolean expected = Boolean.TRUE; // 期望的布尔值true
    Value<?> value = new BooleanValue(ANY_NAME, expected); // 创建BooleanValue实例

    // Act Assert
    assertThatThrownBy(value::getAsDouble).isInstanceOf(UnsupportedOperationException.class); // 断言调用getAsDouble会抛出不支持操作异常
  }

  @Test
  public void getAsString_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsString方法：验证布尔值不能转换为字符串，应抛出异常
    // Arrange
    boolean expected = Boolean.TRUE; // 期望的布尔值true
    Value<?> value = new BooleanValue(ANY_NAME, expected); // 创建BooleanValue实例

    // Act Assert
    assertThatThrownBy(value::getAsString).isInstanceOf(UnsupportedOperationException.class); // 断言调用getAsString会抛出不支持操作异常
  }

  @Test
  public void getAsBytes_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsBytes方法：验证布尔值不能转换为字节数组，应抛出异常
    // Arrange
    boolean expected = Boolean.TRUE; // 期望的布尔值true
    Value<?> value = new BooleanValue(ANY_NAME, expected); // 创建BooleanValue实例

    // Act Assert
    assertThatThrownBy(value::getAsBytes).isInstanceOf(UnsupportedOperationException.class); // 断言调用getAsBytes会抛出不支持操作异常
  }

  @Test
  public void
      getAsByteBuffer_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试getAsByteBuffer方法：验证布尔值不能转换为ByteBuffer，应抛出异常
    // Arrange
    boolean expected = Boolean.TRUE; // 期望的布尔值true
    Value<?> value = new BooleanValue(ANY_NAME, expected); // 创建BooleanValue实例

    // Act Assert
    assertThatThrownBy(value::getAsByteBuffer).isInstanceOf(UnsupportedOperationException.class); // 断言调用getAsByteBuffer会抛出不支持操作异常
  }

  @Test
  public void equals_DifferentObjectsSameValuesGiven_ShouldReturnTrue() { // 测试equals方法：验证两个不同对象但具有相同值和列名时应相等
    // Arrange
    boolean some = Boolean.TRUE; // 测试用的布尔值true
    BooleanValue one = new BooleanValue(ANY_NAME, some); // 创建第一个BooleanValue实例
    BooleanValue another = new BooleanValue(ANY_NAME, some); // 创建第二个BooleanValue实例，列名和值都相同

    // Act
    boolean result = one.equals(another); // 调用equals方法比较两个对象

    // Assert
    assertThat(result).isTrue(); // 断言比较结果为true
  }

  @Test
  public void equals_DifferentObjectsSameValuesDifferentNamesGiven_ShouldReturnFalse() { // 测试equals方法：验证两个对象值相同但列名不同时不相等
    // Arrange
    boolean some = Boolean.TRUE; // 测试用的布尔值true
    BooleanValue one = new BooleanValue(ANY_NAME, some); // 创建第一个BooleanValue实例，列名为ANY_NAME
    BooleanValue another = new BooleanValue(ANOTHER_NAME, some); // 创建第二个BooleanValue实例，列名为ANOTHER_NAME

    // Act
    boolean result = one.equals(another); // 调用equals方法比较两个对象

    // Assert
    assertThat(result).isFalse(); // 断言比较结果为false
  }

  @Test
  public void equals_SameObjectsGiven_ShouldReturnTrue() { // 测试equals方法：验证对象与自身比较应返回true
    // Arrange
    boolean some = Boolean.TRUE; // 测试用的布尔值true
    BooleanValue value = new BooleanValue(ANY_NAME, some); // 创建BooleanValue实例

    // Act
    @SuppressWarnings("SelfEquals")
    boolean result = value.equals(value); // 调用equals方法比较对象与自身，使用注解抑制自比较警告

    // Assert
    assertThat(result).isTrue(); // 断言比较结果为true
  }

  @Test
  public void equals_DifferentObjectsDifferentValuesGiven_ShouldReturnFalse() { // 测试equals方法：验证两个对象值不同时不相等
    // Arrange
    boolean one = Boolean.TRUE; // 第一个布尔值true
    boolean another = Boolean.FALSE; // 第二个布尔值false
    BooleanValue oneValue = new BooleanValue(ANY_NAME, one); // 创建第一个BooleanValue实例，值为true
    BooleanValue anotherValue = new BooleanValue(ANY_NAME, another); // 创建第二个BooleanValue实例，值为false

    // Act
    boolean result = oneValue.equals(anotherValue); // 调用equals方法比较两个对象

    // Assert
    assertThat(result).isFalse(); // 断言比较结果为false
  }

  @Test
  public void equals_DifferentTypesSameValuesGiven_ShouldReturnFalse() { // 测试equals方法：验证BooleanValue与Boolean对象比较应返回false
    // Arrange
    boolean some = Boolean.TRUE; // 测试用的布尔值true
    BooleanValue one = new BooleanValue(ANY_NAME, some); // 创建BooleanValue实例
    Boolean another = some; // 创建Boolean对象，值为true

    // Act
    @SuppressWarnings("EqualsIncompatibleType")
    boolean result = one.equals(another); // 调用equals方法比较BooleanValue与Boolean对象，使用注解抑制不兼容类型警告

    // Assert
    assertThat(result).isFalse(); // 断言比较结果为false
  }

  @Test
  public void compareTo_ThisBiggerThanGiven_ShouldReturnPositive() { // 测试compareTo方法：验证true比false大，应返回正数
    // Arrange
    boolean one = Boolean.TRUE; // 第一个布尔值true
    boolean another = Boolean.FALSE; // 第二个布尔值false
    BooleanValue oneValue = new BooleanValue(ANY_NAME, one); // 创建值为true的BooleanValue实例
    BooleanValue anotherValue = new BooleanValue(ANY_NAME, another); // 创建值为false的BooleanValue实例

    // Act
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo方法比较两个对象

    // Assert
    assertThat(actual > 0).isTrue(); // 断言比较结果大于0
  }

  @Test
  public void compareTo_ThisEqualsToGiven_ShouldReturnZero() { // 测试compareTo方法：验证两个相同值比较应返回0
    // Arrange
    boolean one = Boolean.TRUE; // 第一个布尔值true
    boolean another = Boolean.TRUE; // 第二个布尔值true
    BooleanValue oneValue = new BooleanValue(ANY_NAME, one); // 创建值为true的BooleanValue实例
    BooleanValue anotherValue = new BooleanValue(ANY_NAME, another); // 创建值为true的BooleanValue实例

    // Act
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo方法比较两个对象

    // Assert
    assertThat(actual == 0).isTrue(); // 断言比较结果等于0
  }

  @Test
  public void compareTo_ThisSmallerThanGiven_ShouldReturnNegative() { // 测试compareTo方法：验证false比true小，应返回负数
    // Arrange
    boolean one = Boolean.FALSE; // 第一个布尔值false
    boolean another = Boolean.TRUE; // 第二个布尔值true
    BooleanValue oneValue = new BooleanValue(ANY_NAME, one); // 创建值为false的BooleanValue实例
    BooleanValue anotherValue = new BooleanValue(ANY_NAME, another); // 创建值为true的BooleanValue实例

    // Act
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo方法比较两个对象

    // Assert
    assertThat(actual < 0).isTrue(); // 断言比较结果小于0
  }

  @Test
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试构造函数：验证传入null列名时应抛出空指针异常
    // Act Assert
    assertThatThrownBy(() -> new BooleanValue(null, true)).isInstanceOf(NullPointerException.class); // 断言使用null列名创建BooleanValue会抛出空指针异常
  }
}
