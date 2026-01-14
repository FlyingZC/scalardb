package com.scalar.db.dataloader.cli.command.dataexport; // 数据导出命令包，包含多列键值转换器的测试类

import static org.junit.jupiter.api.Assertions.assertThrows; // 导入JUnit5的断言工具，用于验证是否抛出指定异常

import com.scalar.db.dataloader.core.ColumnKeyValue; // 导入列键值核心类，表示列名和列值的映射关系
import com.scalar.db.dataloader.core.DataLoaderError; // 导入数据加载器错误类，用于构建错误消息
import java.util.Collections; // 导入Java集合工具类，用于创建单元素集合
import org.junit.jupiter.api.Assertions; // 导入JUnit5断言类，提供多种断言方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法

public class MultiColumnKeyValueConverterTest { // 多列键值转换器测试类，用于验证MultiColumnKeyValueConverter的转换逻辑是否正确

  MultiColumnKeyValueConverter multiColumnKeyValueConverter = new MultiColumnKeyValueConverter(); // 实例化多列键值转换器，作为测试对象

  @Test
  void convert_withInvalidValue_ShouldThrowError() { // 测试方法：验证当传入无效值格式时，转换器应抛出非法参数异常
    String value = "id 15"; // 定义无效的输入值，缺少等号分隔符，格式不正确
    IllegalArgumentException thrown = // 声明异常变量，用于捕获并验证抛出的异常
        assertThrows( // 断言方法，验证执行lambda表达式时会抛出指定类型的异常
            IllegalArgumentException.class, // 期望抛出的异常类型
            () -> multiColumnKeyValueConverter.convert(value), // 执行转换操作，传入无效值
            "Expected to throw exception"); // 异常消息描述，用于调试
    Assertions.assertEquals( // 断言实际异常消息与期望消息相等
        DataLoaderError.INVALID_KEY_VALUE_INPUT.buildMessage("id 15"), thrown.getMessage()); // 验证异常消息是否为预期的无效键值输入错误消息
  }

  @Test
  void convert_withValidValue_ShouldReturnColumnKeyValue() { // 测试方法：验证当传入有效值格式时，转换器应正确解析并返回列键值对象
    String value = "id=15"; // 定义有效的输入值，包含等号分隔符，格式正确
    ColumnKeyValue expectedOrder = new ColumnKeyValue("id", "15"); // 创建期望的列键值对象，列名为"id"，列值为"15"
    Assertions.assertEquals( // 断言实际列名与期望列名相等
        Collections.singletonList(expectedOrder).get(0).getColumnName(), // 从单元素集合中获取期望的列名
        multiColumnKeyValueConverter.convert(value).get(0).getColumnName()); // 调用转换器并验证返回结果的列名
    Assertions.assertEquals( // 断言实际列值与期望列值相等
        Collections.singletonList(expectedOrder).get(0).getColumnValue(), // 从单元素集合中获取期望的列值
        multiColumnKeyValueConverter.convert(value).get(0).getColumnValue()); // 调用转换器并验证返回结果的列值
  }
}
