package com.scalar.db.io; // 定义测试类所在的包路径，属于ScalarDB框架的I/O核心模块

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的核心断言方法，用于验证测试结果是否符合预期
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言方法，用于验证是否抛出特定异常

import java.nio.ByteBuffer; // 导入Java NIO的ByteBuffer类，用于处理字节数据的缓冲区操作
import java.nio.charset.StandardCharsets; // 导入标准字符集类，用于指定字符编码格式（如UTF-8）
import java.util.Optional; // 导入Java 8的Optional容器类，用于包装可能为null的值，避免空指针异常
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，用于标记测试方法

public class TextValueTest { // 定义TextValue类的单元测试类，用于测试ScalarDB中文本值（TextValue）的各种行为和边界情况
  private static final String ANY_NAME = "name"; // 定义测试用的常量列名，用于模拟数据库中的列标识符
  private static final String ANOTHER_NAME = "another_name"; // 定义另一个测试用的常量列名，用于测试不同列名的场景

  @Test // 标注为JUnit测试方法，测试TextValue的get方法是否能正确返回构造时设置的值
  public void get_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证当构造函数中传入正确的字符串值时，get方法应返回该值
    // Arrange // 准备阶段：设置测试所需的数据和对象
    String expected = "some_text"; // 定义期望的字符串值，用于后续断言验证
    TextValue value = new TextValue(ANY_NAME, expected); // 创建TextValue实例，传入列名和期望的字符串值

    // Act // 执行阶段：调用被测试的方法
    Optional<String> actual = value.get(); // 调用TextValue的get方法，获取包装在Optional中的字符串值

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual.isPresent()).isTrue(); // 验证Optional对象中确实包含值（非空）
    assertThat(expected.equals(actual.get())).isTrue(); // 验证获取的值与期望值相等
  }

  @Test // 标注为JUnit测试方法，测试TextValue的getAsString方法是否能正确返回字符串值
  public void getAsString_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证当构造函数中传入正确的字符串值时，getAsString方法应返回该值
    // Arrange // 准备阶段：设置测试所需的数据和对象
    String expected = "some_text"; // 定义期望的字符串值，用于后续断言验证
    Value<?> value = new TextValue(ANY_NAME, expected); // 创建TextValue实例，使用Value接口类型引用，测试多态行为

    // Act // 执行阶段：调用被测试的方法
    Optional<String> actual = value.getAsString(); // 调用Value接口的getAsString方法，获取包装在Optional中的字符串值

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual.isPresent()).isTrue(); // 验证Optional对象中确实包含值（非空）
    assertThat(expected.equals(actual.get())).isTrue(); // 验证获取的值与期望值相等
  }

  @Test // 标注为JUnit测试方法，测试TextValue的getAsBytes方法是否能正确将字符串转换为字节数组
  public void getAsBytes_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证当构造函数中传入正确的字符串值时，getAsBytes方法应返回对应的字节数组
    // Arrange // 准备阶段：设置测试所需的数据和对象
    String expected = "some_text"; // 定义期望的字符串值，用于后续断言验证
    Value<?> value = new TextValue(ANY_NAME, expected); // 创建TextValue实例，使用Value接口类型引用

    // Act // 执行阶段：调用被测试的方法
    Optional<byte[]> actual = value.getAsBytes(); // 调用Value接口的getAsBytes方法，获取包装在Optional中的字节数组

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual.isPresent()).isTrue(); // 验证Optional对象中确实包含字节数组（非空）
    assertThat(new String(actual.get(), StandardCharsets.UTF_8)).isEqualTo(expected); // 将字节数组使用UTF-8编码转换回字符串，验证与期望值相等
  }

  @Test // 标注为JUnit测试方法，测试TextValue的getAsByteBuffer方法是否能正确将字符串转换为ByteBuffer
  public void getAsByteBuffer_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证当构造函数中传入正确的字符串值时，getAsByteBuffer方法应返回对应的ByteBuffer对象
    // Arrange // 准备阶段：设置测试所需的数据和对象
    String expected = "some_text"; // 定义期望的字符串值，用于后续断言验证
    Value<?> value = new TextValue(ANY_NAME, expected); // 创建TextValue实例，使用Value接口类型引用

    // Act // 执行阶段：调用被测试的方法
    Optional<ByteBuffer> actual = value.getAsByteBuffer(); // 调用Value接口的getAsByteBuffer方法，获取包装在Optional中的ByteBuffer对象

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual.isPresent()).isTrue(); // 验证Optional对象中确实包含ByteBuffer（非空）
    assertThat(new String(actual.get().array(), StandardCharsets.UTF_8)).isEqualTo(expected); // 从ByteBuffer获取字节数组，使用UTF-8编码转换回字符串，验证与期望值相等
  }

  @Test // 标注为JUnit测试方法，测试TextValue的getAsBoolean方法在调用时应抛出UnsupportedOperationException
  public void
      getAsBoolean_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试方法：验证当尝试将TextValue转换为布尔值时，应抛出不支持操作异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    String expected = "some_text"; // 定义测试用的字符串值
    Value<?> value = new TextValue(ANY_NAME, expected); // 创建TextValue实例，使用Value接口类型引用

    // Act Assert // 执行和断言阶段合并：验证调用方法时抛出预期的异常
    assertThatThrownBy(value::getAsBoolean).isInstanceOf(UnsupportedOperationException.class); // 验证调用getAsBoolean方法时抛出UnsupportedOperationException异常
  }

  @Test // 标注为JUnit测试方法，测试TextValue的getAsInt方法在调用时应抛出UnsupportedOperationException
  public void getAsInt_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试方法：验证当尝试将TextValue转换为整数时，应抛出不支持操作异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    String expected = "some_text"; // 定义测试用的字符串值
    Value<?> value = new TextValue(ANY_NAME, expected); // 创建TextValue实例，使用Value接口类型引用

    // Act Assert // 执行和断言阶段合并：验证调用方法时抛出预期的异常
    assertThatThrownBy(value::getAsInt).isInstanceOf(UnsupportedOperationException.class); // 验证调用getAsInt方法时抛出UnsupportedOperationException异常
  }

  @Test // 标注为JUnit测试方法，测试TextValue的getAsLong方法在调用时应抛出UnsupportedOperationException
  public void getAsLong_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试方法：验证当尝试将TextValue转换为长整数时，应抛出不支持操作异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    String expected = "some_text"; // 定义测试用的字符串值
    Value<?> value = new TextValue(ANY_NAME, expected); // 创建TextValue实例，使用Value接口类型引用

    // Act Assert // 执行和断言阶段合并：验证调用方法时抛出预期的异常
    assertThatThrownBy(value::getAsLong).isInstanceOf(UnsupportedOperationException.class); // 验证调用getAsLong方法时抛出UnsupportedOperationException异常
  }

  @Test // 标注为JUnit测试方法，测试TextValue的getAsFloat方法在调用时应抛出UnsupportedOperationException
  public void getAsFloat_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试方法：验证当尝试将TextValue转换为浮点数时，应抛出不支持操作异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    String expected = "some_text"; // 定义测试用的字符串值
    Value<?> value = new TextValue(ANY_NAME, expected); // 创建TextValue实例，使用Value接口类型引用

    // Act Assert // 执行和断言阶段合并：验证调用方法时抛出预期的异常
    assertThatThrownBy(value::getAsFloat).isInstanceOf(UnsupportedOperationException.class); // 验证调用getAsFloat方法时抛出UnsupportedOperationException异常
  }

  @Test // 标注为JUnit测试方法，测试TextValue的getAsDouble方法在调用时应抛出UnsupportedOperationException
  public void getAsDouble_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试方法：验证当尝试将TextValue转换为双精度浮点数时，应抛出不支持操作异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    String expected = "some_text"; // 定义测试用的字符串值
    Value<?> value = new TextValue(ANY_NAME, expected); // 创建TextValue实例，使用Value接口类型引用

    // Act Assert // 执行和断言阶段合并：验证调用方法时抛出预期的异常
    assertThatThrownBy(value::getAsDouble).isInstanceOf(UnsupportedOperationException.class); // 验证调用getAsDouble方法时抛出UnsupportedOperationException异常
  }

  @Test // 标注为JUnit测试方法，测试TextValue能否正确处理双字节字符（如日文假名）
  public void getWithTwoBytesCharacter_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证当构造函数中传入包含双字节字符的字符串时，get方法应正确返回该字符串
    // Arrange // 准备阶段：设置测试所需的数据和对象
    String expected = "あいうえお"; // 定义包含日文假名的期望字符串值，测试多字节字符支持
    TextValue value = new TextValue(ANY_NAME, expected); // 创建TextValue实例，传入列名和包含双字节字符的字符串值

    // Act // 执行阶段：调用被测试的方法
    Optional<String> actual = value.get(); // 调用TextValue的get方法，获取包装在Optional中的字符串值

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(expected.equals(actual.get())).isTrue(); // 验证获取的值与期望值相等，确保多字节字符被正确处理
  }

  @Test // 标注为JUnit测试方法，测试TextValue的equals方法在不同对象但值相同时应返回true
  public void equals_DifferentObjectsSameValuesGiven_ShouldReturnTrue() { // 测试方法：验证当两个不同的TextValue对象具有相同的列名和值时，equals方法应返回true
    // Arrange // 准备阶段：设置测试所需的数据和对象
    TextValue oneValue = new TextValue(ANY_NAME, "some_text"); // 创建第一个TextValue实例
    TextValue anotherValue = new TextValue(ANY_NAME, "some_text"); // 创建第二个TextValue实例，使用相同的列名和值

    // Act // 执行阶段：调用被测试的方法
    boolean result = oneValue.equals(anotherValue); // 调用equals方法比较两个对象

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(result).isTrue(); // 验证equals方法返回true，因为两个对象的列名和值都相同
  }

  @Test // 标注为JUnit测试方法，测试TextValue的equals方法在不同对象且列名不同时应返回false
  public void equals_DifferentObjectsSameValuesDifferentNamesGiven_ShouldReturnFalse() { // 测试方法：验证当两个不同的TextValue对象具有不同的列名但值相同时，equals方法应返回false
    // Arrange // 准备阶段：设置测试所需的数据和对象
    TextValue oneValue = new TextValue(ANY_NAME, "some_text"); // 创建第一个TextValue实例，使用ANY_NAME列名
    TextValue anotherValue = new TextValue(ANOTHER_NAME, "some_text"); // 创建第二个TextValue实例，使用不同的列名但相同的值

    // Act // 执行阶段：调用被测试的方法
    boolean result = oneValue.equals(anotherValue); // 调用equals方法比较两个对象

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(result).isFalse(); // 验证equals方法返回false，因为列名不同
  }

  @Test // 标注为JUnit测试方法，测试TextValue的equals方法在相同对象时应返回true
  public void equals_SameObjectsGiven_ShouldReturnTrue() { // 测试方法：验证当TextValue对象与自身比较时，equals方法应返回true
    // Arrange // 准备阶段：设置测试所需的数据和对象
    TextValue value = new TextValue(ANY_NAME, "some_text"); // 创建TextValue实例

    // Act // 执行阶段：调用被测试的方法
    @SuppressWarnings("SelfEquals") // 抑制编译器警告，因为这里故意测试对象自身的相等性
    boolean result = value.equals(value); // 调用equals方法，将对象与自身进行比较

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(result).isTrue(); // 验证equals方法返回true，因为对象与自身相等
  }

  @Test // 标注为JUnit测试方法，测试TextValue的equals方法在不同对象且值不同时应返回false
  public void equals_DifferentObjectsDifferentValuesGiven_ShouldReturnFalse() { // 测试方法：验证当两个不同的TextValue对象具有不同的值时，equals方法应返回false
    // Arrange // 准备阶段：设置测试所需的数据和对象
    TextValue oneValue = new TextValue(ANY_NAME, "some_text"); // 创建第一个TextValue实例
    TextValue anotherValue = new TextValue(ANY_NAME, "another_text"); // 创建第二个TextValue实例，使用相同的列名但不同的值

    // Act // 执行阶段：调用被测试的方法
    boolean result = oneValue.equals(anotherValue); // 调用equals方法比较两个对象

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(result).isFalse(); // 验证equals方法返回false，因为值不同
  }

  @Test // 标注为JUnit测试方法，测试TextValue的equals方法在不同类型对象时应返回false
  public void equals_DifferentTypesSameValuesGiven_ShouldReturnFalse() { // 测试方法：验证当TextValue对象与不同类型的Value对象（如BlobValue）比较时，equals方法应返回false
    // Arrange // 准备阶段：设置测试所需的数据和对象
    TextValue oneValue = new TextValue(ANY_NAME, "some_text"); // 创建TextValue实例
    BlobValue anotherValue = new BlobValue(ANY_NAME, "some_text".getBytes(StandardCharsets.UTF_8)); // 创建BlobValue实例，使用相同的列名和对应的字节数组

    // Act // 执行阶段：调用被测试的方法
    @SuppressWarnings("EqualsIncompatibleType") // 抑制编译器警告，因为这里故意测试不同类型的相等性比较
    boolean result = oneValue.equals(anotherValue); // 调用equals方法比较不同类型的对象

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(result).isFalse(); // 验证equals方法返回false，因为对象类型不同
  }

  @Test // 标注为JUnit测试方法，测试TextValue的compareTo方法在当前对象大于给定对象时应返回正数
  public void compareTo_ThisBiggerThanGiven_ShouldReturnPositive() { // 测试方法：验证当当前TextValue对象的字符串值大于给定对象的值时，compareTo方法应返回正数
    // Arrange // 准备阶段：设置测试所需的数据和对象
    TextValue oneValue = new TextValue(ANY_NAME, "some_value2"); // 创建第一个TextValue实例，值为"some_value2"
    TextValue anotherValue = new TextValue(ANY_NAME, "some_value1"); // 创建第二个TextValue实例，值为"some_value1"，按字典序小于第一个

    // Act // 执行阶段：调用被测试的方法
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo方法比较两个对象

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual > 0).isTrue(); // 验证compareTo返回正数，因为"some_value2" > "some_value1"
  }

  @Test // 标注为JUnit测试方法，测试TextValue的compareTo方法在当前对象等于给定对象时应返回0
  public void compareTo_ThisEqualsToGiven_ShouldReturnZero() { // 测试方法：验证当当前TextValue对象的字符串值等于给定对象的值时，compareTo方法应返回0
    // Arrange // 准备阶段：设置测试所需的数据和对象
    TextValue oneValue = new TextValue(ANY_NAME, "some_value"); // 创建第一个TextValue实例
    TextValue anotherValue = new TextValue(ANY_NAME, "some_value"); // 创建第二个TextValue实例，使用相同的值

    // Act // 执行阶段：调用被测试的方法
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo方法比较两个对象

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual == 0).isTrue(); // 验证compareTo返回0，因为两个值相等
  }

  @Test // 标注为JUnit测试方法，测试TextValue的compareTo方法在当前对象小于给定对象时应返回负数
  public void compareTo_ThisSmallerThanGiven_ShouldReturnNegative() { // 测试方法：验证当当前TextValue对象的字符串值小于给定对象的值时，compareTo方法应返回负数
    // Arrange // 准备阶段：设置测试所需的数据和对象
    TextValue oneValue = new TextValue(ANY_NAME, "some_value1"); // 创建第一个TextValue实例，值为"some_value1"
    TextValue anotherValue = new TextValue(ANY_NAME, "some_value2"); // 创建第二个TextValue实例，值为"some_value2"，按字典序大于第一个

    // Act // 执行阶段：调用被测试的方法
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo方法比较两个对象

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual < 0).isTrue(); // 验证compareTo返回负数，因为"some_value1" < "some_value2"
  }

  @Test // 标注为JUnit测试方法，测试TextValue的compareTo方法在当前对象非null而给定对象为null时应返回正数
  public void compareTo_ThisNonNullAndGivenNull_ShouldReturnPositive() { // 测试方法：验证当当前TextValue对象有值而给定对象为null时，compareTo方法应返回正数
    // Arrange // 准备阶段：设置测试所需的数据和对象
    TextValue oneValue = new TextValue(ANY_NAME, "some_value"); // 创建第一个TextValue实例，值为"some_value"
    TextValue anotherValue = new TextValue(ANY_NAME, (byte[]) null); // 创建第二个TextValue实例，使用null值构造

    // Act // 执行阶段：调用被测试的方法
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo方法比较两个对象

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual > 0).isTrue(); // 验证compareTo返回正数，因为非null值被认为大于null
  }

  @Test // 标注为JUnit测试方法，测试TextValue的compareTo方法在当前对象为null而给定对象非null时应返回负数
  public void compareTo_ThisNullAndGivenNonNull_ShouldReturnNegative() { // 测试方法：验证当当前TextValue对象为null而给定对象有值时，compareTo方法应返回负数
    // Arrange // 准备阶段：设置测试所需的数据和对象
    TextValue oneValue = new TextValue(ANY_NAME, (byte[]) null); // 创建第一个TextValue实例，使用null值构造
    TextValue anotherValue = new TextValue(ANY_NAME, "some_value"); // 创建第二个TextValue实例，值为"some_value"

    // Act // 执行阶段：调用被测试的方法
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo方法比较两个对象

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual < 0).isTrue(); // 验证compareTo返回负数，因为null被认为小于非null值
  }

  @Test // 标注为JUnit测试方法，测试TextValue的compareTo方法在两个对象都为null时应返回0
  public void compareTo_ThisAndGivenAreNull_ShouldReturnZero() { // 测试方法：验证当当前TextValue对象和给定对象都为null时，compareTo方法应返回0
    // Arrange // 准备阶段：设置测试所需的数据和对象
    TextValue oneValue = new TextValue(ANY_NAME, (byte[]) null); // 创建第一个TextValue实例，使用null值构造
    TextValue anotherValue = new TextValue(ANY_NAME, (byte[]) null); // 创建第二个TextValue实例，也使用null值构造

    // Act // 执行阶段：调用被测试的方法
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo方法比较两个对象

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual == 0).isTrue(); // 验证compareTo返回0，因为两个null值被认为相等
  }

  @Test // 标注为JUnit测试方法，测试TextValue的构造函数在传入null参数时应抛出NullPointerException
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试方法：验证当构造函数的参数为null时，应抛出空指针异常
    // Act Assert // 执行和断言阶段合并：验证调用构造函数时抛出预期的异常
    assertThatThrownBy(() -> new TextValue(null, (String) null)) // 使用lambda表达式调用构造函数，传入null参数
        .isInstanceOf(NullPointerException.class); // 验证抛出NullPointerException异常
  }
}