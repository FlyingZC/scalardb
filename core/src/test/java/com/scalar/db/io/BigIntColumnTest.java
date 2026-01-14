package com.scalar.db.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

public class BigIntColumnTest { // BigIntColumn的单元测试类，用于验证BigIntColumn类的各种功能和行为是否符合预期

  @Test
  public void of_ProperValueGiven_ShouldReturnWhatsSet() { // 测试使用工厂方法of创建BigIntColumn时，当给定正确的值时，应该返回设置的值
    // Arrange // 准备阶段，用于初始化测试数据和环境

    // Act // 执行阶段，调用被测试的方法
    BigIntColumn column = BigIntColumn.of("col", 100L); // 使用工厂方法创建一个名为"col"、值为100L的BigIntColumn实例

    // Assert // 断言阶段，验证执行结果是否符合预期
    assertThat(column.getName()).isEqualTo("col"); // 验证列名是否为"col"
    assertThat(column.getValue()).isPresent(); // 验证值是否存在（非NULL）
    assertThat(column.getValue().get()).isEqualTo(100L); // 验证Optional中的值是否为100L
    assertThat(column.getBigIntValue()).isEqualTo(100L); // 验证getBigIntValue方法返回的值是否为100L
    assertThat(column.getDataType()).isEqualTo(DataType.BIGINT); // 验证数据类型是否为BIGINT
    assertThat(column.hasNullValue()).isFalse(); // 验证hasNullValue是否返回false（非NULL值）
    assertThat(column.getValueAsObject()).isEqualTo(100L); // 验证作为Object返回的值是否为100L
    assertThatThrownBy(column::getBooleanValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBooleanValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为布尔值
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为int类型
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为float类型
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为double类型
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为Text类型
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为Blob类型
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用getBlobValueAsByteBuffer方法会抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class); // 因为BIGINT类型不支持转换为Blob类型
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用getBlobValueAsBytes方法会抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class); // 因为BIGINT类型不支持转换为Blob类型
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为Date类型
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为Time类型
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为Timestamp类型
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue方法会抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class); // 因为BIGINT类型不支持转换为TimestampTZ类型
  }

  @Test
  public void of_OutOfRangeBigIntValuesGiven_ShouldThrowIllegalArgumentException() { // 测试当给定超出范围的BIGINT值时，应该抛出IllegalArgumentException异常
    // Arrange // 准备阶段，用于初始化测试数据和环境

    // Act Assert // 执行和断言阶段合并，验证执行结果和异常
    assertThatCode(() -> BigIntColumn.of("col", BigIntColumn.MAX_VALUE)).doesNotThrowAnyException(); // 验证使用最大值创建BigIntColumn时不会抛出异常
    assertThatThrownBy(() -> BigIntColumn.of("col", BigIntColumn.MAX_VALUE + 1)) // 验证使用超过最大值的数创建BigIntColumn时应该抛出IllegalArgumentException异常
        .isInstanceOf(IllegalArgumentException.class); // 因为超出了BigIntColumn允许的范围
    assertThatCode(() -> BigIntColumn.of("col", BigIntColumn.MIN_VALUE)).doesNotThrowAnyException(); // 验证使用最小值创建BigIntColumn时不会抛出异常
    assertThatThrownBy(() -> BigIntColumn.of("col", BigIntColumn.MIN_VALUE - 1)) // 验证使用低于最小值的数创建BigIntColumn时应该抛出IllegalArgumentException异常
        .isInstanceOf(IllegalArgumentException.class); // 因为超出了BigIntColumn允许的范围
  }

  @Test
  public void ofNull_ProperValueGiven_ShouldReturnWhatsSet() { // 测试使用工厂方法ofNull创建BigIntColumn时，当给定正确的列名时，应该返回NULL值的列
    // Arrange // 准备阶段，用于初始化测试数据和环境

    // Act // 执行阶段，调用被测试的方法
    BigIntColumn column = BigIntColumn.ofNull("col"); // 使用工厂方法创建一个名为"col"、值为NULL的BigIntColumn实例

    // Assert // 断言阶段，验证执行结果是否符合预期
    assertThat(column.getName()).isEqualTo("col"); // 验证列名是否为"col"
    assertThat(column.getValue()).isNotPresent(); // 验证值是否不存在（NULL）
    assertThat(column.getBigIntValue()).isEqualTo(0L); // 验证getBigIntValue方法返回的默认值是否为0L
    assertThat(column.getDataType()).isEqualTo(DataType.BIGINT); // 验证数据类型是否为BIGINT
    assertThat(column.hasNullValue()).isTrue(); // 验证hasNullValue是否返回true（NULL值）
    assertThat(column.getValueAsObject()).isNull(); // 验证作为Object返回的值是否为null
    assertThatThrownBy(column::getBooleanValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBooleanValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为布尔值
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为int类型
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为float类型
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为double类型
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为Text类型
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为Blob类型
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用getBlobValueAsByteBuffer方法会抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class); // 因为BIGINT类型不支持转换为Blob类型
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用getBlobValueAsBytes方法会抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class); // 因为BIGINT类型不支持转换为Blob类型
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为Date类型
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为Time类型
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为Timestamp类型
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue方法会抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class); // 因为BIGINT类型不支持转换为TimestampTZ类型
  }

  @Test
  public void copyWith_ProperValueGiven_ShouldReturnSameValueButDifferentName() { // 测试使用copyWith方法复制BigIntColumn时，应该返回相同值但不同列名的新实例
    // Arrange // 准备阶段，用于初始化测试数据和环境

    // Act // 执行阶段，调用被测试的方法
    BigIntColumn column = BigIntColumn.of("col", 100L).copyWith("col2"); // 创建一个BigIntColumn实例并使用copyWith方法复制为新列名"col2"

    // Assert // 断言阶段，验证执行结果是否符合预期
    assertThat(column.getName()).isEqualTo("col2"); // 验证新列名是否为"col2"
    assertThat(column.getValue()).isPresent(); // 验证值是否存在（非NULL）
    assertThat(column.getValue().get()).isEqualTo(100L); // 验证Optional中的值是否为100L
    assertThat(column.getBigIntValue()).isEqualTo(100L); // 验证getBigIntValue方法返回的值是否为100L
    assertThat(column.getDataType()).isEqualTo(DataType.BIGINT); // 验证数据类型是否为BIGINT
    assertThat(column.hasNullValue()).isFalse(); // 验证hasNullValue是否返回false（非NULL值）
    assertThat(column.getValueAsObject()).isEqualTo(100L); // 验证作为Object返回的值是否为100L
    assertThatThrownBy(column::getBooleanValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBooleanValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为布尔值
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为int类型
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为float类型
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为double类型
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为Text类型
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为Blob类型
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用getBlobValueAsByteBuffer方法会抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class); // 因为BIGINT类型不支持转换为Blob类型
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用getBlobValueAsBytes方法会抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class); // 因为BIGINT类型不支持转换为Blob类型
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为Date类型
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为Time类型
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue方法会抛出UnsupportedOperationException异常，因为BIGINT类型不支持转换为Timestamp类型
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue方法会抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class); // 因为BIGINT类型不支持转换为TimestampTZ类型
  }

  @Test
  public void compareTo_ShouldReturnProperResults() { // 测试compareTo方法时，应该返回正确的比较结果
    // Arrange // 准备阶段，用于初始化测试数据和环境
    BigIntColumn column = BigIntColumn.of("col", 100L); // 创建一个名为"col"、值为100L的BigIntColumn实例作为比较基准

    // Act Assert // 执行和断言阶段合并，验证执行结果
    assertThat(column.compareTo(BigIntColumn.of("col", 100L))).isEqualTo(0); // 验证与相同值的列比较应该返回0（相等）
    assertThat(column.compareTo(BigIntColumn.of("col", 200L))).isLessThan(0); // 验证与更大值的列比较应该返回负数（小于）
    assertThat(column.compareTo(BigIntColumn.of("col", 0L))).isGreaterThan(0); // 验证与更小值的列比较应该返回正数（大于）
    assertThat(column.compareTo(BigIntColumn.ofNull("col"))).isGreaterThan(0); // 验证与NULL值的列比较应该返回正数（非NULL值大于NULL值）
  }
}
