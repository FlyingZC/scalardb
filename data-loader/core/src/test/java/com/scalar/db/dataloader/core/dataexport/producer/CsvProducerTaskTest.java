package com.scalar.db.dataloader.core.dataexport.producer;

import com.scalar.db.api.Result;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.ResultImpl;
import com.scalar.db.dataloader.core.Constants;
import com.scalar.db.dataloader.core.UnitTestUtils;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import com.scalar.db.io.TextColumn;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CsvProducerTaskTest { // CsvProducerTask的单元测试类，用于验证CSV生产任务在数据导出场景下的正确性，涵盖空结果、有效结果、部分投影、无投影、空值处理等多种测试场景

  TableMetadata mockMetadata; // 模拟的表元数据对象，用于描述表结构信息
  List<String> projectedColumns; // 投影列名列表，指定需要导出的列
  Map<String, DataType> columnData; // 列名到数据类型的映射，用于列类型信息
  CsvProducerTask csvProducerTask; // 被测试的CSV生产任务对象

  @BeforeEach
  void setup() { // 每个测试方法执行前的初始化方法，准备测试所需的元数据、投影列、列数据和CsvProducerTask实例
    mockMetadata = UnitTestUtils.createTestTableMetadata(); // 创建测试用的表元数据
    projectedColumns = UnitTestUtils.getColumnsListOfMetadata(); // 获取元数据中的所有列名作为投影列
    columnData = UnitTestUtils.getColumnData(); // 获取列数据类型映射
    csvProducerTask = new CsvProducerTask(projectedColumns, mockMetadata, columnData, ","); // 创建CsvProducerTask实例，使用逗号作为分隔符
  }

  @Test
  void process_withEmptyResultList_shouldReturnEmptyString() { // 测试当结果列表为空时，process方法应返回空字符串
    List<Result> results = Collections.emptyList(); // 创建一个空的结果列表
    String output = csvProducerTask.process(results); // 调用process方法处理空结果列表
    Assertions.assertEquals("", output); // 断言输出为空字符串
  }

  @Test
  void process_withValidResultList_shouldReturnValidCsvString() { // 测试当结果列表包含有效数据时，process方法应返回格式正确的CSV字符串
    String expectedOutput = // 预期的CSV输出字符串，包含所有列值，按逗号分隔
        "9007199254740992,2147483647,true,0.000000000000000000000000000000000000000000001401298464324817,0.0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000049,test value,YmxvYiB0ZXN0IHZhbHVl,2000-01-01,01:01:01,2000-01-01T01:01,1970-01-21T03:20:41.740Z,0.000000000000000000000000000000000000000000001401298464324817,0.0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000049,test value,YmxvYiB0ZXN0IHZhbHVl,txt value 464654654,2147483647,2147483647,9007199254740992,9007199254740992,test value,2147483647,2147483647,9007199254740992,9007199254740992";
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 创建测试用的列值映射
    Result result = new ResultImpl(values, mockMetadata); // 使用列值和元数据创建Result对象
    List<Result> resultList = new ArrayList<>(); // 创建结果列表
    resultList.add(result); // 将结果添加到列表中
    String output = csvProducerTask.process(resultList); // 调用process方法处理结果列表
    Assertions.assertEquals(expectedOutput, output.trim()); // 断言输出与预期CSV字符串一致（去除首尾空白）
  }

  @Test
  void process_withValidResultListWithMetadata_shouldReturnValidCsvString() { // 测试当结果列表包含有效数据且使用元数据时，process方法应返回格式正确的CSV字符串，验证元数据不影响输出
    csvProducerTask = new CsvProducerTask(projectedColumns, mockMetadata, columnData, ","); // 重新创建CsvProducerTask实例，确保使用元数据
    String expectedOutput = // 预期的CSV输出字符串，与上一个测试相同
        "9007199254740992,2147483647,true,0.000000000000000000000000000000000000000000001401298464324817,0.0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000049,test value,YmxvYiB0ZXN0IHZhbHVl,2000-01-01,01:01:01,2000-01-01T01:01,1970-01-21T03:20:41.740Z,0.000000000000000000000000000000000000000000001401298464324817,0.0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000049,test value,YmxvYiB0ZXN0IHZhbHVl,txt value 464654654,2147483647,2147483647,9007199254740992,9007199254740992,test value,2147483647,2147483647,9007199254740992,9007199254740992";
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 创建测试用的列值映射
    Result result = new ResultImpl(values, mockMetadata); // 使用列值和元数据创建Result对象
    List<Result> resultList = new ArrayList<>(); // 创建结果列表
    resultList.add(result); // 将结果添加到列表中
    String output = csvProducerTask.process(resultList); // 调用process方法处理结果列表
    Assertions.assertEquals(expectedOutput, output.trim()); // 断言输出与预期CSV字符串一致（去除首尾空白）
  }

  @Test
  void process_withValidResultList_withPartialProjections_shouldReturnValidCsvString() { // 测试当结果列表包含有效数据且使用部分投影列时，process方法应返回只包含投影列的CSV字符串
    projectedColumns = UnitTestUtils.getPartialColumnsListWithoutMetadata(); // 获取不包含元数据的部分列名列表
    csvProducerTask = new CsvProducerTask(projectedColumns, mockMetadata, columnData, ","); // 创建CsvProducerTask实例，使用部分投影列
    String expectedOutput = // 预期的CSV输出字符串，只包含部分列的值
        "9007199254740992,2147483647,true,0.000000000000000000000000000000000000000000001401298464324817,0.0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000049";
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 创建测试用的列值映射
    Result result = new ResultImpl(values, mockMetadata); // 使用列值和元数据创建Result对象
    List<Result> resultList = new ArrayList<>(); // 创建结果列表
    resultList.add(result); // 将结果添加到列表中
    String output = csvProducerTask.process(resultList); // 调用process方法处理结果列表
    Assertions.assertEquals(expectedOutput, output.trim()); // 断言输出与预期CSV字符串一致（去除首尾空白）
  }

  @Test
  void process_withValidResultList_withPartialProjectionsAndMetadata_shouldReturnValidCsvString() { // 测试当结果列表包含有效数据且使用部分投影列和元数据时，process方法应返回包含元数据列的CSV字符串
    projectedColumns = UnitTestUtils.getPartialColumnsListWithMetadata(); // 获取包含元数据的部分列名列表
    csvProducerTask = new CsvProducerTask(projectedColumns, mockMetadata, columnData, ","); // 创建CsvProducerTask实例，使用包含元数据的部分投影列
    String expectedOutput = // 预期的CSV输出字符串，包含部分列和元数据列的值
        "9007199254740992,2147483647,true,0.000000000000000000000000000000000000000000001401298464324817,0.0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000049,0.000000000000000000000000000000000000000000001401298464324817,0.0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000049,test value,YmxvYiB0ZXN0IHZhbHVl,txt value 464654654,2147483647,2147483647,9007199254740992,9007199254740992,test value,2147483647,2147483647,9007199254740992,9007199254740992";
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 创建测试用的列值映射
    Result result = new ResultImpl(values, mockMetadata); // 使用列值和元数据创建Result对象
    List<Result> resultList = new ArrayList<>(); // 创建结果列表
    resultList.add(result); // 将结果添加到列表中
    String output = csvProducerTask.process(resultList); // 调用process方法处理结果列表
    Assertions.assertEquals(expectedOutput, output.trim()); // 断言输出与预期CSV字符串一致（去除首尾空白）
  }

  @Test
  void
      process_withValidResultListWithNoProjectionSpecifiedWithoutMetadata_shouldReturnValidCsvString() { // 测试当结果列表包含有效数据且未指定投影列（空列表）且不包含元数据时，process方法应返回所有列的CSV字符串
    csvProducerTask = new CsvProducerTask(Collections.emptyList(), mockMetadata, columnData, ","); // 创建CsvProducerTask实例，投影列为空列表，表示导出所有列
    String expectedOutput = // 预期的CSV输出字符串，包含所有列的值
        "9007199254740992,2147483647,true,0.000000000000000000000000000000000000000000001401298464324817,0.0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000049,test value,YmxvYiB0ZXN0IHZhbHVl,2000-01-01,01:01:01,2000-01-01T01:01,1970-01-21T03:20:41.740Z,0.000000000000000000000000000000000000000000001401298464324817,0.0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000049,test value,YmxvYiB0ZXN0IHZhbHVl,txt value 464654654,2147483647,2147483647,9007199254740992,9007199254740992,test value,2147483647,2147483647,9007199254740992,9007199254740992";
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 创建测试用的列值映射
    Result result = new ResultImpl(values, mockMetadata); // 使用列值和元数据创建Result对象
    List<Result> resultList = new ArrayList<>(); // 创建结果列表
    resultList.add(result); // 将结果添加到列表中
    String output = csvProducerTask.process(resultList); // 调用process方法处理结果列表
    Assertions.assertEquals(expectedOutput, output.trim()); // 断言输出与预期CSV字符串一致（去除首尾空白）
  }

  @Test
  void
      process_withValidResultListWithNoProjectionSpecifiedWithMetadata_shouldReturnValidCsvString() { // 测试当结果列表包含有效数据且未指定投影列（空列表）且包含元数据时，process方法应返回所有列的CSV字符串
    csvProducerTask = new CsvProducerTask(Collections.emptyList(), mockMetadata, columnData, ","); // 创建CsvProducerTask实例，投影列为空列表，表示导出所有列
    String expectedOutput = // 预期的CSV输出字符串，包含所有列的值
        "9007199254740992,2147483647,true,0.000000000000000000000000000000000000000000001401298464324817,0.0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000049,test value,YmxvYiB0ZXN0IHZhbHVl,2000-01-01,01:01:01,2000-01-01T01:01,1970-01-21T03:20:41.740Z,0.000000000000000000000000000000000000000000001401298464324817,0.0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000049,test value,YmxvYiB0ZXN0IHZhbHVl,txt value 464654654,2147483647,2147483647,9007199254740992,9007199254740992,test value,2147483647,2147483647,9007199254740992,9007199254740992";
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 创建测试用的列值映射
    Result result = new ResultImpl(values, mockMetadata); // 使用列值和元数据创建Result对象
    List<Result> resultList = new ArrayList<>(); // 创建结果列表
    resultList.add(result); // 将结果添加到列表中
    String output = csvProducerTask.process(resultList); // 调用process方法处理结果列表
    Assertions.assertEquals(expectedOutput, output.trim()); // 断言输出与预期CSV字符串一致（去除首尾空白）
  }

  @Test
  void
      process_withValidResultListWithTextFieldWithNullValue_shouldReturnValidCsvStringWithCustomNullValueForTextField() { // 测试当结果列表包含文本字段且值为null时，process方法应返回使用自定义空值表示的CSV字符串
    String expectedOutput = // 预期的CSV输出字符串，文本字段位置使用自定义空值表示
        "9007199254740992,2147483647,true,0.000000000000000000000000000000000000000000001401298464324817,0.0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000049,"
            + Constants.CSV_TEXT_NULL_VALUE // 使用常量定义的文本字段空值表示
            + ",YmxvYiB0ZXN0IHZhbHVl,2000-01-01,01:01:01,2000-01-01T01:01,1970-01-21T03:20:41.740Z,0.000000000000000000000000000000000000000000001401298464324817,0.0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000049,test value,YmxvYiB0ZXN0IHZhbHVl,txt value 464654654,2147483647,2147483647,9007199254740992,9007199254740992,test value,2147483647,2147483647,9007199254740992,9007199254740992";
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 创建测试用的列值映射
    String textColName = "col6"; // 获取文本列的名称
    Column<?> col = values.get(textColName); // 获取文本列对象
    if (col instanceof TextColumn) { // 检查是否为文本列类型
      values.put(textColName, TextColumn.of(textColName, null)); // 将文本列的值设置为null
    }
    Result result = new ResultImpl(values, mockMetadata); // 使用修改后的列值和元数据创建Result对象
    List<Result> resultList = new ArrayList<>(); // 创建结果列表
    resultList.add(result); // 将结果添加到列表中
    String output = csvProducerTask.process(resultList); // 调用process方法处理结果列表
    Assertions.assertEquals(expectedOutput, output.trim()); // 断言输出与预期CSV字符串一致（去除首尾空白）

    values.put(textColName, TextColumn.ofNull(textColName)); // 使用ofNull方法创建null文本列
    result = new ResultImpl(values, mockMetadata); // 使用修改后的列值和元数据创建Result对象
    resultList = new ArrayList<>(); // 创建结果列表
    resultList.add(result); // 将结果添加到列表中
    output = csvProducerTask.process(resultList); // 调用process方法处理结果列表
    Assertions.assertEquals(expectedOutput, output.trim()); // 断言输出与预期CSV字符串一致（去除首尾空白），验证两种null创建方式结果相同
  }
}