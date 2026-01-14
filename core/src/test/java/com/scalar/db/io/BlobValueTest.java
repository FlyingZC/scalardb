package com.scalar.db.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;
import org.junit.jupiter.api.Test;

public class BlobValueTest { // BlobValue类的单元测试类，用于测试二进制大对象(BLOB)值的各种行为和边界情况
  private static final String ANY_NAME = "name"; // 测试用的列名常量，用于标识BlobValue对象的名称
  private static final String ANOTHER_NAME = "another_name"; // 测试用的另一个列名常量，用于测试不同名称的场景
  private static final String SOME_TEXT = "some_text"; // 测试用的文本常量，用于生成测试数据
  private static final byte[] SOME_TEXT_BYTES = SOME_TEXT.getBytes(StandardCharsets.UTF_8); // 将文本转换为UTF-8编码的字节数组，作为测试用的二进制数据

  @Test
  public void get_ProperByteArrayValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证通过byte数组构造的BlobValue能够正确返回设置的值
    // Arrange
    byte[] expected = SOME_TEXT_BYTES; // 准备期望的字节数组数据
    BlobValue value = new BlobValue(ANY_NAME, expected); // 创建BlobValue对象，传入列名和字节数组

    // Act
    Optional<byte[]> actual = value.get(); // 调用get方法获取实际的字节数组

    // Assert
    assertThat(actual.isPresent()).isTrue(); // 验证返回的Optional不为空
    assertThat(Arrays.equals(expected, actual.get())).isTrue(); // 验证返回的字节数组内容与期望值相等
    assertThat(expected == actual.get()).isFalse(); // 验证返回的是新的数组对象，不是原对象的引用
  }

  @Test
  public void get_ProperByteBufferValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证通过ByteBuffer构造的BlobValue能够正确返回设置的值
    // Arrange
    byte[] expected = SOME_TEXT_BYTES; // 准备期望的字节数组数据
    BlobValue value = new BlobValue(ANY_NAME, ByteBuffer.wrap(expected)); // 创建BlobValue对象，传入列名和ByteBuffer包装的字节数组

    // Act
    Optional<byte[]> actual = value.get(); // 调用get方法获取实际的字节数组

    // Assert
    assertThat(actual.isPresent()).isTrue(); // 验证返回的Optional不为空
    assertThat(Arrays.equals(expected, actual.get())).isTrue(); // 验证返回的字节数组内容与期望值相等
    assertThat(expected == actual.get()).isFalse(); // 验证返回的是新的数组对象，不是原对象的引用
  }

  @Test
  public void getAsBytes_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证getAsBytes方法能够正确返回字节数组
    // Arrange
    byte[] expected = SOME_TEXT_BYTES; // 准备期望的字节数组数据
    Value<?> value = new BlobValue(ANY_NAME, expected); // 创建BlobValue对象，使用Value接口类型引用

    // Act
    Optional<byte[]> actual = value.getAsBytes(); // 调用getAsBytes方法获取实际的字节数组

    // Assert
    assertThat(actual.isPresent()).isTrue(); // 验证返回的Optional不为空
    assertThat(Arrays.equals(expected, actual.get())).isTrue(); // 验证返回的字节数组内容与期望值相等
    assertThat(expected == actual.get()).isFalse(); // 验证返回的是新的数组对象，不是原对象的引用
  }

  @SuppressWarnings("ReferenceEquality")
  @Test
  public void getAsByteBuffer_ProperValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证getAsByteBuffer方法能够正确返回ByteBuffer对象
    // Arrange
    ByteBuffer expected = ByteBuffer.wrap(SOME_TEXT_BYTES); // 创建ByteBuffer对象包装字节数组
    Value<?> value = new BlobValue(ANY_NAME, expected); // 创建BlobValue对象，传入ByteBuffer
    expected.clear(); // 清空ByteBuffer的position，验证BlobValue内部是否创建了新对象

    // Act
    Optional<ByteBuffer> actual = value.getAsByteBuffer(); // 调用getAsByteBuffer方法获取实际的ByteBuffer

    // Assert
    assertThat(actual.isPresent()).isTrue(); // 验证返回的Optional不为空
    assertThat(actual.get()).isEqualTo(expected); // 验证返回的ByteBuffer内容与期望值相等
    assertThat(expected == actual.get()).isFalse(); // 验证返回的是新的ByteBuffer对象，不是原对象的引用
  }

  @Test
  public void
      getAsBoolean_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试方法：验证BlobValue不支持getAsBoolean方法，应抛出UnsupportedOperationException
    // Arrange
    byte[] expected = SOME_TEXT_BYTES; // 准备测试用的字节数组
    Value<?> value = new BlobValue(ANY_NAME, expected); // 创建BlobValue对象

    // Act Assert
    assertThatThrownBy(value::getAsBoolean).isInstanceOf(UnsupportedOperationException.class); // 验证调用getAsBoolean会抛出UnsupportedOperationException异常
  }

  @Test
  public void getAsInt_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试方法：验证BlobValue不支持getAsInt方法，应抛出UnsupportedOperationException
    // Arrange
    byte[] expected = SOME_TEXT_BYTES; // 准备测试用的字节数组
    Value<?> value = new BlobValue(ANY_NAME, expected); // 创建BlobValue对象

    // Act Assert
    assertThatThrownBy(value::getAsInt).isInstanceOf(UnsupportedOperationException.class); // 验证调用getAsInt会抛出UnsupportedOperationException异常
  }

  @Test
  public void getAsLong_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试方法：验证BlobValue不支持getAsLong方法，应抛出UnsupportedOperationException
    // Arrange
    byte[] expected = SOME_TEXT_BYTES; // 准备测试用的字节数组
    Value<?> value = new BlobValue(ANY_NAME, expected); // 创建BlobValue对象

    // Act Assert
    assertThatThrownBy(value::getAsLong).isInstanceOf(UnsupportedOperationException.class); // 验证调用getAsLong会抛出UnsupportedOperationException异常
  }

  @Test
  public void getAsFloat_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试方法：验证BlobValue不支持getAsFloat方法，应抛出UnsupportedOperationException
    // Arrange
    byte[] expected = SOME_TEXT_BYTES; // 准备测试用的字节数组
    Value<?> value = new BlobValue(ANY_NAME, expected); // 创建BlobValue对象

    // Act Assert
    assertThatThrownBy(value::getAsFloat).isInstanceOf(UnsupportedOperationException.class); // 验证调用getAsFloat会抛出UnsupportedOperationException异常
  }

  @Test
  public void getAsDouble_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试方法：验证BlobValue不支持getAsDouble方法，应抛出UnsupportedOperationException
    // Arrange
    byte[] expected = SOME_TEXT_BYTES; // 准备测试用的字节数组
    Value<?> value = new BlobValue(ANY_NAME, expected); // 创建BlobValue对象

    // Act Assert
    assertThatThrownBy(value::getAsDouble).isInstanceOf(UnsupportedOperationException.class); // 验证调用getAsDouble会抛出UnsupportedOperationException异常
  }

  @Test
  public void getAsString_ProperValueGivenInConstructor_ShouldThrowUnsupportedOperationException() { // 测试方法：验证BlobValue不支持getAsString方法，应抛出UnsupportedOperationException
    // Arrange
    byte[] expected = SOME_TEXT_BYTES; // 准备测试用的字节数组
    Value<?> value = new BlobValue(ANY_NAME, expected); // 创建BlobValue对象

    // Act Assert
    assertThatThrownBy(value::getAsString).isInstanceOf(UnsupportedOperationException.class); // 验证调用getAsString会抛出UnsupportedOperationException异常
  }

  @Test
  public void copyWith_WithValuePresent_ShouldReturnNewBlobWithSameValue() { // 测试方法：验证copyWith方法能够创建具有相同值的新BlobValue对象
    // Arrange
    BlobValue oneValue = new BlobValue(ANY_NAME, SOME_TEXT_BYTES); // 创建一个包含字节数组的BlobValue对象

    // Act
    BlobValue newValue = oneValue.copyWith("new name"); // 调用copyWith方法，使用新名称创建副本

    // Assert
    assertThat(oneValue.get().get()).isEqualTo(newValue.get().get()); // 验证新旧对象的字节数组内容相等
  }

  @Test
  public void copyWith_WithValueEmpty_ShouldReturnNewBlobWithValueEmpty() { // 测试方法：验证copyWith方法在值为空时能够创建空值的新BlobValue对象
    // Arrange
    BlobValue oneValue = new BlobValue(ANY_NAME, (byte[]) null); // 创建一个值为null的BlobValue对象

    // Act
    BlobValue newValue = oneValue.copyWith("new name"); // 调用copyWith方法，使用新名称创建副本

    // Assert
    assertThat(newValue.get()).isEmpty(); // 验证新对象的值为空（Optional为empty）
  }

  @Test
  public void equals_DifferentObjectsSameValuesGiven_ShouldReturnTrue() { // 测试方法：验证不同对象但值相等的BlobValue对象equals方法返回true
    // Arrange
    BlobValue oneValue = new BlobValue(ANY_NAME, SOME_TEXT_BYTES); // 创建第一个BlobValue对象
    BlobValue anotherValue = new BlobValue(ANY_NAME, SOME_TEXT.getBytes(StandardCharsets.UTF_8)); // 创建第二个BlobValue对象，使用相同的数据重新编码

    // Act
    boolean result = oneValue.equals(anotherValue); // 调用equals方法比较两个对象

    // Assert
    assertThat(result).isTrue(); // 验证equals返回true，因为值相等
  }

  @Test
  public void equals_DifferentObjectsSameValuesDifferentNamesGiven_ShouldReturnFalse() { // 测试方法：验证不同名称的BlobValue对象equals方法返回false
    // Arrange
    BlobValue oneValue = new BlobValue(ANY_NAME, SOME_TEXT_BYTES); // 创建第一个BlobValue对象
    BlobValue anotherValue =
        new BlobValue(ANOTHER_NAME, SOME_TEXT.getBytes(StandardCharsets.UTF_8)); // 创建第二个BlobValue对象，使用不同的名称

    // Act
    boolean result = oneValue.equals(anotherValue); // 调用equals方法比较两个对象

    // Assert
    assertThat(result).isFalse(); // 验证equals返回false，因为名称不同
  }

  @Test
  public void equals_SameObjectsGiven_ShouldReturnTrue() { // 测试方法：验证对象与自身比较equals方法返回true
    // Arrange
    BlobValue value = new BlobValue(ANY_NAME, SOME_TEXT_BYTES); // 创建BlobValue对象

    // Act
    @SuppressWarnings("SelfEquals")
    boolean result = value.equals(value); // 调用equals方法比较对象与自身

    // Assert
    assertThat(result).isTrue(); // 验证equals返回true，因为对象与自身相等
  }

  @Test
  public void equals_DifferentObjectsDifferentValuesGiven_ShouldReturnFalse() { // 测试方法：验证不同值的BlobValue对象equals方法返回false
    // Arrange
    BlobValue oneValue = new BlobValue(ANY_NAME, SOME_TEXT_BYTES); // 创建第一个BlobValue对象
    BlobValue anotherValue =
        new BlobValue(ANY_NAME, "another_text".getBytes(StandardCharsets.UTF_8)); // 创建第二个BlobValue对象，使用不同的值

    // Act
    boolean result = oneValue.equals(anotherValue); // 调用equals方法比较两个对象

    // Assert
    assertThat(result).isFalse(); // 验证equals返回false，因为值不同
  }

  @Test
  public void equals_DifferentTypesSameValuesGiven_ShouldReturnFalse() { // 测试方法：验证不同类型的Value对象equals方法返回false
    // Arrange
    BlobValue oneValue = new BlobValue(ANY_NAME, SOME_TEXT_BYTES); // 创建BlobValue对象
    TextValue anotherValue = new TextValue(ANY_NAME, SOME_TEXT); // 创建TextValue对象，类型不同

    // Act
    @SuppressWarnings("EqualsIncompatibleType")
    boolean result = oneValue.equals(anotherValue); // 调用equals方法比较不同类型的对象

    // Assert
    assertThat(result).isFalse(); // 验证equals返回false，因为类型不同
  }

  @Test
  public void compareTo_ThisBiggerThanGiven_ShouldReturnPositive() { // 测试方法：验证当前对象大于给定对象时compareTo返回正数
    // Arrange
    BlobValue oneValue = new BlobValue(ANY_NAME, "some_value2".getBytes(StandardCharsets.UTF_8)); // 创建较大的BlobValue对象
    BlobValue anotherValue =
        new BlobValue(ANY_NAME, "some_value1".getBytes(StandardCharsets.UTF_8)); // 创建较小的BlobValue对象

    // Act
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo方法比较两个对象

    // Assert
    assertThat(actual > 0).isTrue(); // 验证返回值大于0，表示当前对象大于给定对象
  }

  @Test
  public void compareTo_ThisEqualsToGiven_ShouldReturnZero() { // 测试方法：验证当前对象等于给定对象时compareTo返回0
    // Arrange
    BlobValue oneValue = new BlobValue(ANY_NAME, "some_value".getBytes(StandardCharsets.UTF_8)); // 创建第一个BlobValue对象
    BlobValue anotherValue = new BlobValue(ANY_NAME, "some_value".getBytes(StandardCharsets.UTF_8)); // 创建相等的第二个BlobValue对象

    // Act
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo方法比较两个对象

    // Assert
    assertThat(actual == 0).isTrue(); // 验证返回值等于0，表示两个对象相等
  }

  @Test
  public void compareTo_ThisSmallerThanGiven_ShouldReturnNegative() { // 测试方法：验证当前对象小于给定对象时compareTo返回负数
    // Arrange
    BlobValue oneValue = new BlobValue(ANY_NAME, "some_value1".getBytes(StandardCharsets.UTF_8)); // 创建较小的BlobValue对象
    BlobValue anotherValue =
        new BlobValue(ANY_NAME, "some_value2".getBytes(StandardCharsets.UTF_8)); // 创建较大的BlobValue对象

    // Act
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo方法比较两个对象

    // Assert
    assertThat(actual < 0).isTrue(); // 验证返回值小于0，表示当前对象小于给定对象
  }

  @Test
  public void compareTo_ThisNonNullAndGivenNull_ShouldReturnPositive() { // 测试方法：验证当前对象非空而给定对象为null时compareTo返回正数
    // Arrange
    BlobValue oneValue = new BlobValue(ANY_NAME, "some_value".getBytes(StandardCharsets.UTF_8)); // 创建非空的BlobValue对象
    BlobValue anotherValue = new BlobValue(ANY_NAME, (byte[]) null); // 创建值为null的BlobValue对象

    // Act
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo方法比较两个对象

    // Assert
    assertThat(actual > 0).isTrue(); // 验证返回值大于0，表示非空对象大于null对象
  }

  @Test
  public void compareTo_ThisNullAndGivenNonNull_ShouldReturnNegative() { // 测试方法：验证当前对象为null而给定对象非空时compareTo返回负数
    // Arrange
    BlobValue oneValue = new BlobValue(ANY_NAME, (byte[]) null); // 创建值为null的BlobValue对象
    BlobValue anotherValue = new BlobValue(ANY_NAME, "some_value".getBytes(StandardCharsets.UTF_8)); // 创建非空的BlobValue对象

    // Act
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo方法比较两个对象

    // Assert
    assertThat(actual < 0).isTrue(); // 验证返回值小于0，表示null对象小于非空对象
  }

  @Test
  public void compareTo_ThisAndGivenAreNull_ShouldReturnZero() { // 测试方法：验证两个对象都为null时compareTo返回0
    // Arrange
    BlobValue oneValue = new BlobValue(ANY_NAME, (byte[]) null); // 创建值为null的第一个BlobValue对象
    BlobValue anotherValue = new BlobValue(ANY_NAME, (byte[]) null); // 创建值为null的第二个BlobValue对象

    // Act
    int actual = oneValue.compareTo(anotherValue); // 调用compareTo方法比较两个对象

    // Assert
    assertThat(actual == 0).isTrue(); // 验证返回值等于0，表示两个null对象相等
  }

  @Test
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试方法：验证构造函数在传入null名称时应抛出NullPointerException
    // Act Assert
    assertThatThrownBy(() -> new BlobValue(null, (byte[]) null)) // 尝试创建名称为null的BlobValue对象
        .isInstanceOf(NullPointerException.class); // 验证抛出NullPointerException异常
  }
}
