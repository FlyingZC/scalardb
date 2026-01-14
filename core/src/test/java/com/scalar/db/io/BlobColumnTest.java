package com.scalar.db.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

public class BlobColumnTest { // BlobColumn类的单元测试类，用于测试BLOB类型列的各种操作行为

  @Test
  public void of_ProperByteBufferValueGiven_ShouldReturnWhatsSet() { // 测试使用ByteBuffer创建BlobColumn时是否正确返回设置的值
    // Arrange // 测试准备阶段，本测试无需特殊准备

    // Act // 测试执行阶段
    BlobColumn column = // 创建一个名为"col"的BlobColumn，值为ByteBuffer包装的"blob"字节数组
        BlobColumn.of("col", ByteBuffer.wrap("blob".getBytes(StandardCharsets.UTF_8)));

    // Assert // 测试断言阶段，验证返回结果是否符合预期
    assertThat(column.getName()).isEqualTo("col"); // 验证列名为"col"
    assertThat(column.getValue()).isPresent(); // 验证Optional包装的值存在
    assertThat(column.getValue().get()) // 验证Optional中的实际值是包含"blob"字节的ByteBuffer
        .isEqualTo(ByteBuffer.wrap("blob".getBytes(StandardCharsets.UTF_8)));
    assertThat(column.getBlobValue()) // 验证getBlobValue方法返回的值是包含"blob"字节的ByteBuffer
        .isEqualTo(ByteBuffer.wrap("blob".getBytes(StandardCharsets.UTF_8)));
    assertThat(column.getBlobValueAsByteBuffer()) // 验证getBlobValueAsByteBuffer方法返回的值是包含"blob"字节的ByteBuffer
        .isEqualTo(ByteBuffer.wrap("blob".getBytes(StandardCharsets.UTF_8)));
    assertThat(column.getBlobValueAsBytes()).isEqualTo("blob".getBytes(StandardCharsets.UTF_8)); // 验证getBlobValueAsBytes方法返回的字节数组是"blob"的UTF-8编码
    assertThat(column.getDataType()).isEqualTo(DataType.BLOB); // 验证数据类型为BLOB
    assertThat(column.hasNullValue()).isFalse(); // 验证该列不包含null值
    assertThat(column.getValueAsObject()) // 验证getValueAsObject方法返回的值是包含"blob"字节的ByteBuffer
        .isEqualTo(ByteBuffer.wrap("blob".getBytes(StandardCharsets.UTF_8)));
    assertThatThrownBy(column::getBooleanValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBooleanValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue会抛出UnsupportedOperationException
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  public void of_ProperByteArrayValueGiven_ShouldReturnWhatsSet() { // 测试使用字节数组创建BlobColumn时是否正确返回设置的值
    // Arrange // 测试准备阶段，本测试无需特殊准备

    // Act // 测试执行阶段
    BlobColumn column = BlobColumn.of("col", "blob".getBytes(StandardCharsets.UTF_8)); // 创建一个名为"col"的BlobColumn，值为"blob"字符串的UTF-8字节数组

    // Assert // 测试断言阶段，验证返回结果是否符合预期
    assertThat(column.getName()).isEqualTo("col"); // 验证列名为"col"
    assertThat(column.getValue()).isPresent(); // 验证Optional包装的值存在
    assertThat(column.getValue().get()) // 验证Optional中的实际值是包含"blob"字节的ByteBuffer
        .isEqualTo(ByteBuffer.wrap("blob".getBytes(StandardCharsets.UTF_8)));
    assertThat(column.getBlobValue()) // 验证getBlobValue方法返回的值是包含"blob"字节的ByteBuffer
        .isEqualTo(ByteBuffer.wrap("blob".getBytes(StandardCharsets.UTF_8)));
    assertThat(column.getBlobValueAsByteBuffer()) // 验证getBlobValueAsByteBuffer方法返回的值是包含"blob"字节的ByteBuffer
        .isEqualTo(ByteBuffer.wrap("blob".getBytes(StandardCharsets.UTF_8)));
    assertThat(column.getBlobValueAsBytes()).isEqualTo("blob".getBytes(StandardCharsets.UTF_8)); // 验证getBlobValueAsBytes方法返回的字节数组是"blob"的UTF-8编码
    assertThat(column.getDataType()).isEqualTo(DataType.BLOB); // 验证数据类型为BLOB
    assertThat(column.hasNullValue()).isFalse(); // 验证该列不包含null值
    assertThat(column.getValueAsObject()) // 验证getValueAsObject方法返回的值是包含"blob"字节的ByteBuffer
        .isEqualTo(ByteBuffer.wrap("blob".getBytes(StandardCharsets.UTF_8)));
    assertThatThrownBy(column::getBooleanValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBooleanValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue会抛出UnsupportedOperationException
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  public void ofNull_ProperValueGiven_ShouldReturnWhatsSet() { // 测试创建null值的BlobColumn时是否正确返回null值
    // Arrange // 测试准备阶段，本测试无需特殊准备

    // Act // 测试执行阶段
    BlobColumn column = BlobColumn.ofNull("col"); // 创建一个名为"col"且值为null的BlobColumn

    // Assert // 测试断言阶段，验证返回结果是否符合预期
    assertThat(column.getName()).isEqualTo("col"); // 验证列名为"col"
    assertThat(column.getValue()).isNotPresent(); // 验证Optional包装的值不存在
    assertThat(column.getBlobValue()).isNull(); // 验证getBlobValue方法返回null
    assertThat(column.getBlobValueAsByteBuffer()).isNull(); // 验证getBlobValueAsByteBuffer方法返回null
    assertThat(column.getBlobValueAsBytes()).isNull(); // 验证getBlobValueAsBytes方法返回null
    assertThat(column.getDataType()).isEqualTo(DataType.BLOB); // 验证数据类型为BLOB
    assertThat(column.hasNullValue()).isTrue(); // 验证该列包含null值
    assertThat(column.getValueAsObject()).isNull(); // 验证getValueAsObject方法返回null
    assertThatThrownBy(column::getBooleanValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBooleanValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue会抛出UnsupportedOperationException
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  public void copyWith_ProperValueGiven_ShouldReturnSameValueButDifferentName() { // 测试copyWith方法是否正确复制列并修改列名
    // Arrange // 测试准备阶段，本测试无需特殊准备

    // Act // 测试执行阶段
    BlobColumn column = // 创建一个名为"col"的BlobColumn，然后使用copyWith方法复制并改名为"col2"
        BlobColumn.of("col", ByteBuffer.wrap("blob".getBytes(StandardCharsets.UTF_8)))
            .copyWith("col2");

    // Assert // 测试断言阶段，验证返回结果是否符合预期
    assertThat(column.getName()).isEqualTo("col2"); // 验证列名已改为"col2"
    assertThat(column.getValue()).isPresent(); // 验证Optional包装的值存在
    assertThat(column.getValue().get()) // 验证Optional中的实际值仍然是包含"blob"字节的ByteBuffer
        .isEqualTo(ByteBuffer.wrap("blob".getBytes(StandardCharsets.UTF_8)));
    assertThat(column.getBlobValue()) // 验证getBlobValue方法返回的值仍然是包含"blob"字节的ByteBuffer
        .isEqualTo(ByteBuffer.wrap("blob".getBytes(StandardCharsets.UTF_8)));
    assertThat(column.getBlobValueAsByteBuffer()) // 验证getBlobValueAsByteBuffer方法返回的值仍然是包含"blob"字节的ByteBuffer
        .isEqualTo(ByteBuffer.wrap("blob".getBytes(StandardCharsets.UTF_8)));
    assertThat(column.getBlobValueAsBytes()).isEqualTo("blob".getBytes(StandardCharsets.UTF_8)); // 验证getBlobValueAsBytes方法返回的字节数组仍然是"blob"的UTF-8编码
    assertThat(column.getDataType()).isEqualTo(DataType.BLOB); // 验证数据类型为BLOB
    assertThat(column.hasNullValue()).isFalse(); // 验证该列不包含null值
    assertThat(column.getValueAsObject()) // 验证getValueAsObject方法返回的值仍然是包含"blob"字节的ByteBuffer
        .isEqualTo(ByteBuffer.wrap("blob".getBytes(StandardCharsets.UTF_8)));
    assertThatThrownBy(column::getBooleanValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBooleanValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue会抛出UnsupportedOperationException
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue会抛出UnsupportedOperationException
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  public void compareTo_ShouldReturnProperResults() { // 测试compareTo方法的比较逻辑是否正确
    // Arrange // 测试准备阶段
    BlobColumn column = BlobColumn.of("col", new byte[] {1, 1, 1, 1}); // 创建一个包含字节数组{1,1,1,1}的BlobColumn作为比较基准

    // Act Assert // 测试执行和断言阶段
    assertThat(column.compareTo(BlobColumn.of("col", new byte[] {1, 1, 1, 1}))).isEqualTo(0); // 验证与相同字节数组的BlobColumn比较返回0（相等）
    assertThat(column.compareTo(BlobColumn.of("col", new byte[] {-1, -1, -1, -1}))).isLessThan(0); // 验证与包含负数字节数组的BlobColumn比较返回负数（当前值更大）
    assertThat(column.compareTo(BlobColumn.of("col", new byte[] {0, 0, 0, 0}))).isGreaterThan(0); // 验证与全0字节数组的BlobColumn比较返回正数（当前值更大）
    assertThat(column.compareTo(BlobColumn.ofNull("col"))).isGreaterThan(0); // 验证与null值的BlobColumn比较返回正数（当前值更大）
  }
}
