package com.scalar.db.dataloader.cli.command.dataexport;

import static org.junit.jupiter.api.Assertions.assertThrows;

import com.scalar.db.api.Scan;
import com.scalar.db.dataloader.core.DataLoaderError;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class ScanOrderingConverterTest { // ScanOrderingConverter的单元测试类，用于验证扫描排序转换器在处理各种输入格式时的正确性和异常处理能力
  ScanOrderingConverter scanOrderingConverter = new ScanOrderingConverter(); // 测试用的转换器实例，用于执行实际的转换逻辑测试

  @Test
  void callConvert_withInvalidValue_shouldThrowException() { // 测试方法：验证当传入无效的排序值格式时，转换器应该抛出IllegalArgumentException异常
    String value = "id ASC"; // 定义一个无效的输入值，使用了空格分隔而非等号分隔，不符合预期的key=value格式
    IllegalArgumentException thrown = // 声明异常接收变量，用于捕获assertThrows方法抛出的异常对象
        assertThrows( // JUnit5断言方法，用于验证执行指定lambda表达式时会抛出预期的异常类型
            IllegalArgumentException.class, // 期望抛出的异常类型，表示输入参数不符合要求
            () -> scanOrderingConverter.convert(value), // 执行转换操作的lambda表达式，传入无效值以触发异常
            "Expected to throw exception"); // 断言失败时的提示信息，用于说明测试意图
    Assertions.assertEquals( // 验证异常消息是否符合预期，确保错误信息的准确性
        DataLoaderError.INVALID_KEY_VALUE_INPUT.buildMessage(value), // 构建预期的错误消息，使用DataLoaderError工具类生成标准化的错误信息
        thrown.getMessage()); // 获取实际抛出异常的消息内容，与预期消息进行比对
  }

  @Test
  void callConvert_withValidValueAndOrderAscending_shouldReturnScanOrdering() { // 测试方法：验证当传入有效的排序值格式且包含升序和降序时，转换器能够正确解析并返回Scan.Ordering列表
    String value = "id=ASC,age=DESC"; // 定义一个有效的输入值，包含两个排序条件，id字段升序排列，age字段降序排列，使用逗号分隔多个条件
    List<Scan.Ordering> expectedOrder = new ArrayList<>(); // 创建预期的排序结果列表，用于与实际转换结果进行比对
    expectedOrder.add(Scan.Ordering.asc("id")); // 向预期列表添加第一个排序条件：id字段按升序排列
    expectedOrder.add(Scan.Ordering.desc("age")); // 向预期列表添加第二个排序条件：age字段按降序排列
    Assertions.assertEquals(expectedOrder, scanOrderingConverter.convert(value)); // 断言实际转换结果与预期结果完全一致，验证转换逻辑的正确性
  }

  @Test
  void callConvert_withValidValueAndOrderDescending_shouldReturnScanOrdering() { // 测试方法：验证当传入有效的排序值格式且仅包含降序时，转换器能够正确解析并返回包含单个Scan.Ordering的列表
    String value = "id=desc"; // 定义一个有效的输入值，仅包含一个排序条件，id字段降序排列，使用小写的desc关键字
    List<Scan.Ordering> expectedOrder = Collections.singletonList(Scan.Ordering.desc("id")); // 创建包含单个元素的不可变列表，作为预期的排序结果，id字段按降序排列
    Assertions.assertEquals(expectedOrder, scanOrderingConverter.convert(value)); // 断言实际转换结果与预期结果完全一致，验证转换器对小写排序关键字的兼容性
  }
}
