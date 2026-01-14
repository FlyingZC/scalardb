package com.scalar.db.dataloader.core.dataexport.producer; // 定义JsonLineProducerTask测试类的包路径

import com.fasterxml.jackson.databind.node.ObjectNode; // 导入Jackson库的ObjectNode类，用于表示JSON对象节点
import com.scalar.db.api.Result; // 导入ScalarDB的Result接口，表示查询结果
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的TableMetadata接口，表示表元数据
import com.scalar.db.common.ResultImpl; // 导入ScalarDB的ResultImpl实现类，用于创建测试结果对象
import com.scalar.db.dataloader.core.UnitTestUtils; // 导入单元测试工具类，提供测试数据和辅助方法
import com.scalar.db.io.Column; // 导入ScalarDB的Column类，表示数据库列
import com.scalar.db.io.DataType; // 导入ScalarDB的DataType枚举，表示数据类型
import java.util.ArrayList; // 导入Java集合框架的ArrayList类
import java.util.Collections; // 导入Java集合框架的Collections工具类
import java.util.List; // 导入Java集合框架的List接口
import java.util.Map; // 导入Java集合框架的Map接口
import org.junit.jupiter.api.Assertions; // 导入JUnit5的断言类，用于验证测试结果
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法

class JsonLineProducerTaskTest { // JsonLineProducerTask的单元测试类，用于验证JSON Lines格式数据导出功能的正确性
  TableMetadata mockMetadata; // 模拟的表元数据对象，用于测试中提供表结构信息
  List<String> projectedColumns; // 投影列名列表，指定需要导出的列
  Map<String, DataType> columnData; // 列名到数据类型的映射，用于类型转换和验证
  JsonLineProducerTask jsonLineProducerTask; // 被测试的JsonLineProducerTask实例，负责将结果转换为JSON Lines格式

  @BeforeEach // JUnit5注解，标记在每个测试方法执行前运行的初始化方法
  void setup() { // 测试环境初始化方法，为每个测试用例准备必要的测试数据和环境
    mockMetadata = UnitTestUtils.createTestTableMetadata(); // 使用工具类创建模拟的表元数据对象
    projectedColumns = UnitTestUtils.getColumnsListOfMetadata(); // 获取元数据中的完整列名列表
    columnData = UnitTestUtils.getColumnData(); // 获取列名到数据类型的映射关系
    jsonLineProducerTask = new JsonLineProducerTask(projectedColumns, mockMetadata, columnData); // 创建JsonLineProducerTask实例，传入投影列、元数据和列类型信息
  } // setup方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  void process_withEmptyResultList_shouldReturnEmptyString() { // 测试方法：验证当结果列表为空时，process方法应返回空字符串
    List<Result> results = Collections.emptyList(); // 创建空的Result列表，模拟无查询结果的情况
    String output = jsonLineProducerTask.process(results); // 调用process方法处理空结果列表，获取输出字符串
    Assertions.assertEquals("", output); // 断言验证输出结果为空字符串，确保空结果列表被正确处理
  } // 测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  void process_withValidResultList_shouldReturnValidJsonLineString() { // 测试方法：验证当结果列表有效时，process方法应返回正确的JSON Lines格式字符串
    ObjectNode rootNode = UnitTestUtils.getOutputDataWithMetadata(); // 获取包含元数据的预期输出数据（JSON对象节点）
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 创建测试用的列值映射，模拟数据库查询结果
    Result result = new ResultImpl(values, mockMetadata); // 使用ResultImpl创建Result对象，封装测试数据和元数据
    List<Result> resultList = new ArrayList<>(); // 创建Result列表，用于存储待处理的结果
    resultList.add(result); // 将创建的Result对象添加到结果列表中
    String output = jsonLineProducerTask.process(resultList); // 调用process方法处理结果列表，获取JSON Lines格式的输出字符串
    Assertions.assertEquals(rootNode.toString(), output.trim()); // 断言验证输出字符串与预期JSON对象节点一致（去除前后空格后比较）
  } // 测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  void process_withValidResultListWithMetadata_shouldReturnValidJsonLineString() { // 测试方法：验证当结果列表有效且包含元数据时，process方法应返回正确的JSON Lines格式字符串
    jsonLineProducerTask = new JsonLineProducerTask(projectedColumns, mockMetadata, columnData); // 重新创建JsonLineProducerTask实例，确保使用包含元数据的配置
    ObjectNode rootNode = UnitTestUtils.getOutputDataWithMetadata(); // 获取包含元数据的预期输出数据（JSON对象节点）
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 创建测试用的列值映射，模拟数据库查询结果
    Result result = new ResultImpl(values, mockMetadata); // 使用ResultImpl创建Result对象，封装测试数据和元数据
    List<Result> resultList = new ArrayList<>(); // 创建Result列表，用于存储待处理的结果
    resultList.add(result); // 将创建的Result对象添加到结果列表中
    String output = jsonLineProducerTask.process(resultList); // 调用process方法处理结果列表，获取JSON Lines格式的输出字符串
    Assertions.assertEquals(rootNode.toString(), output.trim()); // 断言验证输出字符串与预期JSON对象节点一致（去除前后空格后比较）
  } // 测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  void process_withValidResultList_withPartialProjections_shouldReturnValidJsonLineString() { // 测试方法：验证当结果列表有效且使用部分列投影时，process方法应返回正确的JSON Lines格式字符串
    projectedColumns = UnitTestUtils.getPartialColumnsListWithoutMetadata(); // 获取部分列名列表（不包含元数据列），模拟部分列投影场景
    jsonLineProducerTask = new JsonLineProducerTask(projectedColumns, mockMetadata, columnData); // 使用部分列投影创建JsonLineProducerTask实例
    ObjectNode rootNode = UnitTestUtils.getPartialOutputDataWithoutMetadata(); // 获取不包含元数据的部分预期输出数据（JSON对象节点）
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 创建测试用的列值映射，模拟数据库查询结果
    Result result = new ResultImpl(values, mockMetadata); // 使用ResultImpl创建Result对象，封装测试数据和元数据
    List<Result> resultList = new ArrayList<>(); // 创建Result列表，用于存储待处理的结果
    resultList.add(result); // 将创建的Result对象添加到结果列表中
    String output = jsonLineProducerTask.process(resultList); // 调用process方法处理结果列表，获取JSON Lines格式的输出字符串
    Assertions.assertEquals(rootNode.toString(), output.trim()); // 断言验证输出字符串与预期JSON对象节点一致（去除前后空格后比较）
  } // 测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  void
      process_withValidResultList_withPartialProjectionsAndMetadata_shouldReturnValidJsonLineString() { // 测试方法：验证当结果列表有效且使用部分列投影并包含元数据时，process方法应返回正确的JSON Lines格式字符串
    projectedColumns = UnitTestUtils.getPartialColumnsListWithMetadata(); // 获取部分列名列表（包含元数据列），模拟部分列投影带元数据场景
    jsonLineProducerTask = new JsonLineProducerTask(projectedColumns, mockMetadata, columnData); // 使用部分列投影（含元数据）创建JsonLineProducerTask实例
    ObjectNode rootNode = UnitTestUtils.getPartialOutputDataWithMetadata(); // 获取包含元数据的部分预期输出数据（JSON对象节点）
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 创建测试用的列值映射，模拟数据库查询结果
    Result result = new ResultImpl(values, mockMetadata); // 使用ResultImpl创建Result对象，封装测试数据和元数据
    List<Result> resultList = new ArrayList<>(); // 创建Result列表，用于存储待处理的结果
    resultList.add(result); // 将创建的Result对象添加到结果列表中
    String output = jsonLineProducerTask.process(resultList); // 调用process方法处理结果列表，获取JSON Lines格式的输出字符串
    Assertions.assertEquals(rootNode.toString(), output.trim()); // 断言验证输出字符串与预期JSON对象节点一致（去除前后空格后比较）
  } // 测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  void
      process_withValidResultListWithNoProjectionSpecifiedWithoutMetadata_shouldReturnValidJsonLineString() { // 测试方法：验证当结果列表有效且未指定投影列时，process方法应返回包含所有列的JSON Lines格式字符串（不带元数据）
    jsonLineProducerTask =
        new JsonLineProducerTask(Collections.emptyList(), mockMetadata, columnData); // 使用空的投影列列表创建JsonLineProducerTask实例，表示导出所有列
    ObjectNode rootNode = UnitTestUtils.getOutputDataWithMetadata(); // 获取预期输出数据（JSON对象节点）
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 创建测试用的列值映射，模拟数据库查询结果
    Result result = new ResultImpl(values, mockMetadata); // 使用ResultImpl创建Result对象，封装测试数据和元数据
    List<Result> resultList = new ArrayList<>(); // 创建Result列表，用于存储待处理的结果
    resultList.add(result); // 将创建的Result对象添加到结果列表中
    String output = jsonLineProducerTask.process(resultList); // 调用process方法处理结果列表，获取JSON Lines格式的输出字符串
    Assertions.assertEquals(rootNode.toString(), output.trim()); // 断言验证输出字符串与预期JSON对象节点一致（去除前后空格后比较）
  } // 测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  void
      process_withValidResultListWithNoProjectionSpecifiedWithMetadata_shouldReturnValidJsonLineString() { // 测试方法：验证当结果列表有效且未指定投影列时，process方法应返回包含所有列的JSON Lines格式字符串（带元数据）
    jsonLineProducerTask =
        new JsonLineProducerTask(Collections.emptyList(), mockMetadata, columnData); // 使用空的投影列列表创建JsonLineProducerTask实例，表示导出所有列
    ObjectNode rootNode = UnitTestUtils.getOutputDataWithMetadata(); // 获取预期输出数据（JSON对象节点）
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 创建测试用的列值映射，模拟数据库查询结果
    Result result = new ResultImpl(values, mockMetadata); // 使用ResultImpl创建Result对象，封装测试数据和元数据
    List<Result> resultList = new ArrayList<>(); // 创建Result列表，用于存储待处理的结果
    resultList.add(result); // 将创建的Result对象添加到结果列表中
    String output = jsonLineProducerTask.process(resultList); // 调用process方法处理结果列表，获取JSON Lines格式的输出字符串
    Assertions.assertEquals(rootNode.toString(), output.trim()); // 断言验证输出字符串与预期JSON对象节点一致（去除前后空格后比较）
  } // 测试方法结束
} // JsonLineProducerTaskTest类定义结束