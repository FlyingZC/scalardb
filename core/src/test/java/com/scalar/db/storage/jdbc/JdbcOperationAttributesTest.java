package com.scalar.db.storage.jdbc;

import static org.assertj.core.api.Assertions.assertThat;

import com.scalar.db.api.Delete;
import com.scalar.db.api.Put;
import com.scalar.db.io.Key;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

public class JdbcOperationAttributesTest { // JdbcOperationAttributes的单元测试类，用于测试JDBC操作属性的功能

  @Test
  public void
      isLeftOuterVirtualTablePutIfIsNullOnRightColumnsConversionEnabled_WithoutAttribute_ShouldReturnTrue() { // 测试方法：验证在没有设置属性的情况下，左外连接虚拟表的Put操作如果右列为null时的转换功能是否默认启用
    // Arrange // 准备阶段：创建测试数据和环境
    Put put =
        Put.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 1)).build(); // 创建一个Put操作对象，指定命名空间为"ns"，表名为"tbl"，分区键为整数值1

    // Act // 执行阶段：调用被测试的方法
    boolean result =
        JdbcOperationAttributes.isLeftOuterVirtualTablePutIfIsNullOnRightColumnsConversionEnabled(
            put); // 调用JdbcOperationAttributes的静态方法，检查Put操作的左外连接虚拟表右列null转换是否启用

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(result).isTrue(); // 断言结果为true，验证默认情况下该转换功能是启用的
  }

  @Test
  public void
      isLeftOuterVirtualTablePutIfIsNullOnRightColumnsConversionEnabled_WithTrueAttribute_ShouldReturnTrue() { // 测试方法：验证在设置属性为true的情况下，左外连接虚拟表的Put操作如果右列为null时的转换功能是否返回true
    // Arrange // 准备阶段：创建测试数据和环境
    Map<String, String> attributes = new HashMap<>(); // 创建一个属性映射Map，用于存储操作属性
    JdbcOperationAttributes.setLeftOuterVirtualTablePutIfIsNullOnRightColumnsConversionEnabled(
        attributes, true); // 调用静态方法设置属性，将左外连接虚拟表Put操作的右列null转换功能设置为启用

    Put put =
        Put.newBuilder()
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为整数值1
            .attributes(attributes) // 将属性Map设置到Put操作中
            .build(); // 构建Put操作对象

    // Act // 执行阶段：调用被测试的方法
    boolean result =
        JdbcOperationAttributes.isLeftOuterVirtualTablePutIfIsNullOnRightColumnsConversionEnabled(
            put); // 调用静态方法，检查Put操作的左外连接虚拟表右列null转换是否启用

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(result).isTrue(); // 断言结果为true，验证属性设置为true时该功能确实被启用
  }

  @Test
  public void
      isLeftOuterVirtualTablePutIfIsNullOnRightColumnsConversionEnabled_WithFalseAttribute_ShouldReturnFalse() { // 测试方法：验证在设置属性为false的情况下，左外连接虚拟表的Put操作如果右列为null时的转换功能是否返回false
    // Arrange // 准备阶段：创建测试数据和环境
    Map<String, String> attributes = new HashMap<>(); // 创建一个属性映射Map，用于存储操作属性
    JdbcOperationAttributes.setLeftOuterVirtualTablePutIfIsNullOnRightColumnsConversionEnabled(
        attributes, false); // 调用静态方法设置属性，将左外连接虚拟表Put操作的右列null转换功能设置为禁用

    Put put =
        Put.newBuilder()
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为整数值1
            .attributes(attributes) // 将属性Map设置到Put操作中
            .build(); // 构建Put操作对象

    // Act // 执行阶段：调用被测试的方法
    boolean result =
        JdbcOperationAttributes.isLeftOuterVirtualTablePutIfIsNullOnRightColumnsConversionEnabled(
            put); // 调用静态方法，检查Put操作的左外连接虚拟表右列null转换是否启用

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(result).isFalse(); // 断言结果为false，验证属性设置为false时该功能确实被禁用
  }

  @Test
  public void
      setLeftOuterVirtualTablePutIfIsNullOnRightColumnsConversionEnabled_ShouldSetAttributeProperly() { // 测试方法：验证设置左外连接虚拟表Put操作的右列null转换属性的方法是否正确设置属性值
    // Arrange // 准备阶段：创建测试数据和环境
    Map<String, String> attributes = new HashMap<>(); // 创建一个空的属性映射Map

    // Act // 执行阶段：调用被测试的方法
    JdbcOperationAttributes.setLeftOuterVirtualTablePutIfIsNullOnRightColumnsConversionEnabled(
        attributes, false); // 调用静态方法，将左外连接虚拟表Put操作的右列null转换属性设置为false

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(attributes)
        .containsEntry( // 断言attributes映射中包含指定的键值对
            JdbcOperationAttributes
                .LEFT_OUTER_VIRTUAL_TABLE_PUT_IF_IS_NULL_ON_RIGHT_COLUMNS_CONVERSION_ENABLED, // 使用JdbcOperationAttributes类中定义的常量作为键
            "false"); // 验证对应的值为字符串"false"
  }

  @Test
  public void
      isLeftOuterVirtualTableDeleteIfIsNullOnRightColumnsAllowed_WithoutAttribute_ShouldReturnFalse() { // 测试方法：验证在没有设置属性的情况下，左外连接虚拟表的Delete操作如果右列为null时是否允许，默认应该返回false
    // Arrange // 准备阶段：创建测试数据和环境
    Delete delete =
        Delete.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 1)).build(); // 创建一个Delete操作对象，指定命名空间为"ns"，表名为"tbl"，分区键为整数值1

    // Act // 执行阶段：调用被测试的方法
    boolean result =
        JdbcOperationAttributes.isLeftOuterVirtualTableDeleteIfIsNullOnRightColumnsAllowed(delete); // 调用JdbcOperationAttributes的静态方法，检查Delete操作的左外连接虚拟表右列null是否允许

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(result).isFalse(); // 断言结果为false，验证默认情况下该功能是不允许的
  }

  @Test
  public void
      isLeftOuterVirtualTableDeleteIfIsNullOnRightColumnsAllowed_WithTrueAttribute_ShouldReturnTrue() { // 测试方法：验证在设置属性为true的情况下，左外连接虚拟表的Delete操作如果右列为null时是否允许，应该返回true
    // Arrange // 准备阶段：创建测试数据和环境
    Map<String, String> attributes = new HashMap<>(); // 创建一个属性映射Map，用于存储操作属性
    JdbcOperationAttributes.setLeftOuterVirtualTableDeleteIfIsNullOnRightColumnsAllowed(
        attributes, true); // 调用静态方法设置属性，将左外连接虚拟表Delete操作的右列null允许设置为启用

    Delete delete =
        Delete.newBuilder()
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为整数值1
            .attributes(attributes) // 将属性Map设置到Delete操作中
            .build(); // 构建Delete操作对象

    // Act // 执行阶段：调用被测试的方法
    boolean result =
        JdbcOperationAttributes.isLeftOuterVirtualTableDeleteIfIsNullOnRightColumnsAllowed(delete); // 调用静态方法，检查Delete操作的左外连接虚拟表右列null是否允许

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(result).isTrue(); // 断言结果为true，验证属性设置为true时该功能确实被允许
  }

  @Test
  public void
      isLeftOuterVirtualTableDeleteIfIsNullOnRightColumnsAllowed_WithFalseAttribute_ShouldReturnFalse() { // 测试方法：验证在设置属性为false的情况下，左外连接虚拟表的Delete操作如果右列为null时是否允许，应该返回false
    // Arrange // 准备阶段：创建测试数据和环境
    Map<String, String> attributes = new HashMap<>(); // 创建一个属性映射Map，用于存储操作属性
    JdbcOperationAttributes.setLeftOuterVirtualTableDeleteIfIsNullOnRightColumnsAllowed(
        attributes, false); // 调用静态方法设置属性，将左外连接虚拟表Delete操作的右列null允许设置为禁用

    Delete delete =
        Delete.newBuilder()
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为整数值1
            .attributes(attributes) // 将属性Map设置到Delete操作中
            .build(); // 构建Delete操作对象

    // Act // 执行阶段：调用被测试的方法
    boolean result =
        JdbcOperationAttributes.isLeftOuterVirtualTableDeleteIfIsNullOnRightColumnsAllowed(delete); // 调用静态方法，检查Delete操作的左外连接虚拟表右列null是否允许

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(result).isFalse(); // 断言结果为false，验证属性设置为false时该功能确实不被允许
  }

  @Test
  public void
      setLeftOuterVirtualTableDeleteIfIsNullOnRightColumnsAllowed_ShouldSetAttributeProperly() { // 测试方法：验证设置左外连接虚拟表Delete操作的右列null允许属性的方法是否正确设置属性值
    // Arrange // 准备阶段：创建测试数据和环境
    Map<String, String> attributes = new HashMap<>(); // 创建一个空的属性映射Map

    // Act // 执行阶段：调用被测试的方法
    JdbcOperationAttributes.setLeftOuterVirtualTableDeleteIfIsNullOnRightColumnsAllowed(
        attributes, true); // 调用静态方法，将左外连接虚拟表Delete操作的右列null允许属性设置为true

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(attributes)
        .containsEntry( // 断言attributes映射中包含指定的键值对
            JdbcOperationAttributes
                .LEFT_OUTER_VIRTUAL_TABLE_DELETE_IF_IS_NULL_ON_RIGHT_COLUMNS_ALLOWED, // 使用JdbcOperationAttributes类中定义的常量作为键
            "true"); // 验证对应的值为字符串"true"
  }
}