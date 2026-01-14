package com.scalar.db.dataloader.core.dataexport.producer; // 包声明，定义该测试类所在的包路径，属于数据导出生产者模块

import com.fasterxml.jackson.databind.node.ObjectNode; // 导入Jackson库的ObjectNode类，用于表示JSON对象节点
import com.scalar.db.api.Result; // 导入ScalarDB的Result接口，表示数据库查询结果
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的TableMetadata接口，表示表的元数据信息
import com.scalar.db.common.ResultImpl; // 导入ScalarDB的ResultImpl实现类，是Result接口的具体实现
import com.scalar.db.dataloader.core.UnitTestUtils; // 导入单元测试工具类，提供测试数据生成和辅助方法
import com.scalar.db.io.Column; // 导入ScalarDB的Column类，表示数据库列的值
import com.scalar.db.io.DataType; // 导入ScalarDB的DataType枚举，定义支持的数据类型
import java.util.ArrayList; // 导入Java集合框架的ArrayList类，用于动态数组
import java.util.Collections; // 导入Java集合框架的Collections工具类，提供集合操作方法
import java.util.List; // 导入Java集合框架的List接口，表示有序列表
import java.util.Map; // 导入Java集合框架的Map接口，表示键值对映射
import org.junit.jupiter.api.Assertions; // 导入JUnit5的Assertions类，提供断言方法用于验证测试结果
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法

class JsonProducerTaskTest { // 测试类，用于测试JsonProducerTask的功能，验证JSON数据导出任务的各种场景
  TableMetadata mockMetadata; // 成员变量，模拟的表元数据对象，用于测试中提供表结构信息
  List<String> projectedColumns; // 成员变量，投影列名列表，指定需要导出的列
  Map<String, DataType> columnData; // 成员变量，列名到数据类型的映射，存储各列的数据类型信息
  JsonProducerTask jsonProducerTask; // 成员变量，被测试的JsonProducerTask实例，负责执行JSON导出任务

  @BeforeEach // JUnit5注解，标记在每次测试方法执行前运行的初始化方法
  void setup() { // 测试初始化方法，在每个测试用例执行前准备测试环境
    mockMetadata = UnitTestUtils.createTestTableMetadata(); // 调用工具类创建测试用的表元数据对象
    projectedColumns = UnitTestUtils.getColumnsListOfMetadata(); // 调用工具类获取元数据中的所有列名列表
    columnData = UnitTestUtils.getColumnData(); // 调用工具类获取列名到数据类型的映射
    jsonProducerTask = new JsonProducerTask(projectedColumns, mockMetadata, columnData, true); // 创建JsonProducerTask实例，传入投影列、元数据、列数据和是否包含元数据的标志
  } // setup方法结束

  @Test // JUnit5注解，标记测试方法
  void process_withEmptyResultList_shouldReturnEmptyString() { // 测试方法：验证处理空结果列表时返回空字符串
    List<Result> results = Collections.emptyList(); // 创建空的结果列表，模拟没有数据的场景
    String output = jsonProducerTask.process(results); // 调用JsonProducerTask的process方法处理空结果列表
    Assertions.assertEquals(" ", output); // 断言输出结果为单个空格，验证空列表的处理逻辑
  } // 测试方法结束

  @Test // JUnit5注解，标记测试方法
  void process_withValidResultList_shouldReturnValidJsonString() { // 测试方法：验证处理有效结果列表时返回有效的JSON字符串
    ObjectNode rootNode = UnitTestUtils.getOutputDataWithMetadata(); // 调用工具类获取包含元数据的预期输出JSON对象
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 调用工具类创建测试用的列值映射
    Result result = new ResultImpl(values, mockMetadata); // 使用列值和元数据创建ResultImpl实例
    List<Result> resultList = new ArrayList<>(); // 创建结果列表用于存储Result对象
    resultList.add(result); // 将创建的Result对象添加到结果列表中
    String output = jsonProducerTask.process(resultList); // 调用JsonProducerTask的process方法处理结果列表
    Assertions.assertEquals(rootNode.toPrettyString(), output.trim()); // 断言输出结果与预期的格式化JSON字符串匹配
  } // 测试方法结束

  @Test // JUnit5注解，标记测试方法
  void process_withValidResultListWithMetadata_shouldReturnValidJsonString() { // 测试方法：验证处理包含元数据的有效结果列表时返回有效的JSON字符串
    jsonProducerTask = new JsonProducerTask(projectedColumns, mockMetadata, columnData, true); // 重新创建JsonProducerTask实例，启用元数据包含标志
    ObjectNode rootNode = UnitTestUtils.getOutputDataWithMetadata(); // 调用工具类获取包含元数据的预期输出JSON对象
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 调用工具类创建测试用的列值映射
    Result result = new ResultImpl(values, mockMetadata); // 使用列值和元数据创建ResultImpl实例
    List<Result> resultList = new ArrayList<>(); // 创建结果列表用于存储Result对象
    resultList.add(result); // 将创建的Result对象添加到结果列表中
    String output = jsonProducerTask.process(resultList); // 调用JsonProducerTask的process方法处理结果列表
    Assertions.assertEquals(rootNode.toPrettyString(), output.trim()); // 断言输出结果与预期的格式化JSON字符串匹配
  } // 测试方法结束

  @Test // JUnit5注解，标记测试方法
  void process_withValidResultList_withPartialProjections_shouldReturnValidJsonLineString() { // 测试方法：验证处理部分投影列的有效结果列表时返回有效的JSON行字符串
    projectedColumns = UnitTestUtils.getPartialColumnsListWithoutMetadata(); // 调用工具类获取不包含元数据的部分列名列表
    jsonProducerTask = new JsonProducerTask(projectedColumns, mockMetadata, columnData, false); // 创建JsonProducerTask实例，禁用元数据包含标志
    ObjectNode rootNode = UnitTestUtils.getPartialOutputDataWithoutMetadata(); // 调用工具类获取不包含元数据的部分输出JSON对象
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 调用工具类创建测试用的列值映射
    Result result = new ResultImpl(values, mockMetadata); // 使用列值和元数据创建ResultImpl实例
    List<Result> resultList = new ArrayList<>(); // 创建结果列表用于存储Result对象
    resultList.add(result); // 将创建的Result对象添加到结果列表中
    String output = jsonProducerTask.process(resultList); // 调用JsonProducerTask的process方法处理结果列表
    Assertions.assertEquals(rootNode.toString(), output.trim()); // 断言输出结果与预期的JSON字符串匹配（未格式化）
  } // 测试方法结束

  @Test // JUnit5注解，标记测试方法
  void
      process_withValidResultList_withPartialProjectionsAndMetadata_shouldReturnValidJsonLineString() { // 测试方法：验证处理部分投影列且包含元数据的有效结果列表时返回有效的JSON行字符串
    projectedColumns = UnitTestUtils.getPartialColumnsListWithMetadata(); // 调用工具类获取包含元数据的部分列名列表
    jsonProducerTask = new JsonProducerTask(projectedColumns, mockMetadata, columnData, false); // 创建JsonProducerTask实例，禁用元数据包含标志
    ObjectNode rootNode = UnitTestUtils.getPartialOutputDataWithMetadata(); // 调用工具类获取包含元数据的部分输出JSON对象
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 调用工具类创建测试用的列值映射
    Result result = new ResultImpl(values, mockMetadata); // 使用列值和元数据创建ResultImpl实例
    List<Result> resultList = new ArrayList<>(); // 创建结果列表用于存储Result对象
    resultList.add(result); // 将创建的Result对象添加到结果列表中
    String output = jsonProducerTask.process(resultList); // 调用JsonProducerTask的process方法处理结果列表
    Assertions.assertEquals(rootNode.toString(), output.trim()); // 断言输出结果与预期的JSON字符串匹配（未格式化）
  } // 测试方法结束

  @Test // JUnit5注解，标记测试方法
  void
      process_withValidResultListWithNoProjectionSpecifiedWithoutMetadata_shouldReturnValidJsonLineString() { // 测试方法：验证处理未指定投影列且不包含元数据的有效结果列表时返回有效的JSON行字符串
    jsonProducerTask =
        new JsonProducerTask(Collections.emptyList(), mockMetadata, columnData, true); // 创建JsonProducerTask实例，使用空列表作为投影列，启用元数据包含标志
    ObjectNode rootNode = UnitTestUtils.getOutputDataWithMetadata(); // 调用工具类获取包含元数据的预期输出JSON对象
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 调用工具类创建测试用的列值映射
    Result result = new ResultImpl(values, mockMetadata); // 使用列值和元数据创建ResultImpl实例
    List<Result> resultList = new ArrayList<>(); // 创建结果列表用于存储Result对象
    resultList.add(result); // 将创建的Result对象添加到结果列表中
    String output = jsonProducerTask.process(resultList); // 调用JsonProducerTask的process方法处理结果列表
    Assertions.assertEquals(rootNode.toPrettyString(), output.trim()); // 断言输出结果与预期的格式化JSON字符串匹配
  } // 测试方法结束

  @Test // JUnit5注解，标记测试方法
  void
      process_withValidResultListWithNoProjectionSpecifiedWithMetadata_shouldReturnValidJsonLineString() { // 测试方法：验证处理未指定投影列且包含元数据的有效结果列表时返回有效的JSON行字符串
    jsonProducerTask =
        new JsonProducerTask(Collections.emptyList(), mockMetadata, columnData, true); // 创建JsonProducerTask实例，使用空列表作为投影列，启用元数据包含标志
    ObjectNode rootNode = UnitTestUtils.getOutputDataWithMetadata(); // 调用工具类获取包含元数据的预期输出JSON对象
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 调用工具类创建测试用的列值映射
    Result result = new ResultImpl(values, mockMetadata); // 使用列值和元数据创建ResultImpl实例
    List<Result> resultList = new ArrayList<>(); // 创建结果列表用于存储Result对象
    resultList.add(result); // 将创建的Result对象添加到结果列表中
    String output = jsonProducerTask.process(resultList); // 调用JsonProducerTask的process方法处理结果列表
    Assertions.assertEquals(rootNode.toPrettyString(), output.trim()); // 断言输出结果与预期的格式化JSON字符串匹配
  } // 测试方法结束
} // 测试类结束