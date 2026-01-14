package com.scalar.db.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

public class BooleanColumnTest { // BooleanColumn类的单元测试类，用于测试布尔类型列的各种行为和功能

  @Test
  public void of_ProperValueGiven_ShouldReturnWhatsSet() { // 测试BooleanColumn.of()方法，验证传入有效布尔值时能否正确创建并返回设置值的列对象
    // Arrange // 准备测试数据和环境（此处为空，因为测试数据在Act阶段准备）

    // Act // 执行被测试的操作，创建一个名为"col"、值为true的BooleanColumn对象
    BooleanColumn column = BooleanColumn.of("col", true);

    // Assert // 验证执行结果是否符合预期，检查列名、值、数据类型等属性是否正确
    assertThat(column.getName()).isEqualTo("col"); // 验证列名是否为"col"
    assertThat(column.getValue()).isPresent(); // 验证Optional值是否存在（即非null值）
    assertThat(column.getValue().get()).isTrue(); // 验证值是否为true
    assertThat(column.getBooleanValue()).isTrue(); // 验证getBooleanValue()方法返回true
    assertThat(column.getDataType()).isEqualTo(DataType.BOOLEAN); // 验证数据类型是否为BOOLEAN
    assertThat(column.hasNullValue()).isFalse(); // 验证是否不是null值
    assertThat(column.getValueAsObject()).isEqualTo(true); // 验证作为对象返回的值是否为true
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()会抛出不支持操作异常
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()会抛出不支持操作异常
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()会抛出不支持操作异常
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()会抛出不支持操作异常
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()会抛出不支持操作异常
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()会抛出不支持操作异常
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用getBlobValueAsByteBuffer()会抛出不支持操作异常
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用getBlobValueAsBytes()会抛出不支持操作异常
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()会抛出不支持操作异常
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()会抛出不支持操作异常
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()会抛出不支持操作异常
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue()会抛出不支持操作异常
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  public void ofNull_ProperValueGiven_ShouldReturnWhatsSet() { // 测试BooleanColumn.ofNull()方法，验证创建null值布尔列的行为
    // Arrange // 准备测试数据和环境（此处为空，因为测试数据在Act阶段准备）

    // Act // 执行被测试的操作，创建一个名为"col"、值为null的BooleanColumn对象
    BooleanColumn column = BooleanColumn.ofNull("col");

    // Assert // 验证执行结果是否符合预期，检查null值列的各项属性
    assertThat(column.getName()).isEqualTo("col"); // 验证列名是否为"col"
    assertThat(column.getValue()).isNotPresent(); // 验证Optional值不存在（即为null值）
    assertThat(column.getBooleanValue()).isFalse(); // 验证getBooleanValue()返回false（null值的默认行为）
    assertThat(column.getDataType()).isEqualTo(DataType.BOOLEAN); // 验证数据类型仍为BOOLEAN
    assertThat(column.hasNullValue()).isTrue(); // 验证是否为null值
    assertThat(column.getValueAsObject()).isNull(); // 验证作为对象返回的值为null
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()会抛出不支持操作异常
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()会抛出不支持操作异常
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()会抛出不支持操作异常
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()会抛出不支持操作异常
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()会抛出不支持操作异常
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()会抛出不支持操作异常
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用getBlobValueAsByteBuffer()会抛出不支持操作异常
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用getBlobValueAsBytes()会抛出不支持操作异常
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()会抛出不支持操作异常
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()会抛出不支持操作异常
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()会抛出不支持操作异常
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue()会抛出不支持操作异常
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  public void copyWith_ProperValueGiven_ShouldReturnSameValueButDifferentName() { // 测试copyWith()方法，验证复制列并更改名称的功能
    // Arrange // 准备测试数据和环境（此处为空，因为测试数据在Act阶段准备）

    // Act // 执行被测试的操作，创建一个BooleanColumn对象并使用copyWith()方法复制为"col2"名称
    BooleanColumn column = BooleanColumn.of("col", true).copyWith("col2");

    // Assert // 验证执行结果是否符合预期，检查复制后的列名称改变但值保持不变
    assertThat(column.getName()).isEqualTo("col2"); // 验证新列名是否为"col2"
    assertThat(column.getValue()).isPresent(); // 验证Optional值存在
    assertThat(column.getValue().get()).isTrue(); // 验证值仍为true
    assertThat(column.getBooleanValue()).isTrue(); // 验证getBooleanValue()返回true
    assertThat(column.getDataType()).isEqualTo(DataType.BOOLEAN); // 验证数据类型为BOOLEAN
    assertThat(column.hasNullValue()).isFalse(); // 验证不是null值
    assertThat(column.getValueAsObject()).isEqualTo(true); // 验证作为对象返回的值为true
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()会抛出不支持操作异常
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()会抛出不支持操作异常
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()会抛出不支持操作异常
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()会抛出不支持操作异常
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()会抛出不支持操作异常
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()会抛出不支持操作异常
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用getBlobValueAsByteBuffer()会抛出不支持操作异常
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用getBlobValueAsBytes()会抛出不支持操作异常
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()会抛出不支持操作异常
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()会抛出不支持操作异常
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()会抛出不支持操作异常
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue()会抛出不支持操作异常
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  public void compareTo_ShouldReturnProperResults() { // 测试compareTo()方法，验证布尔列之间的比较功能是否正确
    // Arrange // 准备测试数据，创建一个值为true的BooleanColumn对象作为比较基准
    BooleanColumn column = BooleanColumn.of("col", true);

    // Act Assert // 执行并验证比较操作的结果
    assertThat(column.compareTo(BooleanColumn.of("col", true))).isEqualTo(0); // 验证true与true比较返回0（相等）
    assertThat(column.compareTo(BooleanColumn.of("col", false))).isGreaterThan(0); // 验证true与false比较返回大于0（true大于false）
    assertThat(BooleanColumn.of("col", false).compareTo(BooleanColumn.of("col", true))) // 验证false与true比较返回小于0
        .isLessThan(0);
    assertThat(column.compareTo(BooleanColumn.ofNull("col"))).isGreaterThan(0); // 验证true与null比较返回大于0（非null大于null）
  }
}