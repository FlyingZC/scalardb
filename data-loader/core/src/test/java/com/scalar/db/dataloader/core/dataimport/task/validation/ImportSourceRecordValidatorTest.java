package com.scalar.db.dataloader.core.dataimport.task.validation; // 指定测试类所在的包路径，位于数据导入任务验证子模块中

import com.fasterxml.jackson.databind.JsonNode; // 导入Jackson库的JsonNode类，用于处理JSON数据结构
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的TableMetadata类，用于获取表的元数据信息
import com.scalar.db.dataloader.core.DataLoaderError; // 导入数据加载器错误类，用于定义和处理错误消息
import com.scalar.db.dataloader.core.UnitTestUtils; // 导入单元测试工具类，提供测试所需的辅助方法和数据
import java.util.HashSet; // 导入Java集合框架的HashSet类，用于创建哈希集合
import java.util.Set; // 导入Java集合框架的Set接口，用于存储不重复的元素集合
import org.junit.jupiter.api.Assertions; // 导入JUnit5的断言类，用于编写测试断言
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法

class ImportSourceRecordValidatorTest { // 测试类，专门用于验证ImportSourceRecordValidator类的功能，确保源记录验证逻辑的正确性

  TableMetadata mockMetadata = UnitTestUtils.createTestTableMetadata(); // 成员变量，使用工具类创建模拟的表元数据对象，供测试方法共享使用

  @Test // JUnit5测试注解，标记下面的方法为测试方法
  void // 测试方法的返回类型为void
      validateSourceRecord_withValidData_shouldReturnValidImportSourceRecordValidationResultWithoutErrors() { // 测试方法名描述：使用有效数据验证源记录时，应返回无错误的验证结果
    Set<String> partitionKeyNames = mockMetadata.getPartitionKeyNames(); // 从模拟表元数据中获取分区键名称集合，用于验证源记录的分区键
    Set<String> clusteringKeyNames = mockMetadata.getClusteringKeyNames(); // 从模拟表元数据中获取聚类键名称集合，用于验证源记录的聚类键
    Set<String> columnNames = mockMetadata.getColumnNames(); // 从模拟表元数据中获取所有列名集合，用于验证源记录的完整性
    JsonNode sourceRecord = UnitTestUtils.getOutputDataWithoutMetadata(); // 使用工具类获取不包含元数据的输出数据作为源记录，用于测试验证逻辑
    ImportSourceRecordValidationResult result = // 声明验证结果变量，用于存储验证方法的返回值
        ImportSourceRecordValidator.validateSourceRecord( // 调用ImportSourceRecordValidator的静态方法验证源记录，传入分区键、聚类键、列名、源记录、是否所有列必填标志和表元数据
            partitionKeyNames, clusteringKeyNames, columnNames, sourceRecord, false, mockMetadata); // 参数：分区键集合、聚类键集合、列名集合、源记录JSON节点、非必填模式标志、表元数据对象
    Assertions.assertTrue(result.getColumnsWithErrors().isEmpty()); // 断言验证结果中的错误列集合为空，验证有效数据应该没有错误
  } // 测试方法结束

  @Test // JUnit5测试注解，标记下面的方法为测试方法
  void // 测试方法的返回类型为void
      validateSourceRecord_withValidDataWithAllColumnsRequired_shouldReturnValidImportSourceRecordValidationResultWithoutErrors() { // 测试方法名描述：使用有效数据且所有列必填时验证源记录，应返回无错误的验证结果
    Set<String> partitionKeyNames = mockMetadata.getPartitionKeyNames(); // 从模拟表元数据中获取分区键名称集合，用于验证源记录的分区键
    Set<String> clusteringKeyNames = mockMetadata.getClusteringKeyNames(); // 从模拟表元数据中获取聚类键名称集合，用于验证源记录的聚类键
    Set<String> columnNames = mockMetadata.getColumnNames(); // 从模拟表元数据中获取所有列名集合，用于验证源记录的完整性
    JsonNode sourceRecord = UnitTestUtils.getOutputDataWithoutMetadata(); // 使用工具类获取不包含元数据的输出数据作为源记录，用于测试验证逻辑
    ImportSourceRecordValidationResult result = // 声明验证结果变量，用于存储验证方法的返回值
        ImportSourceRecordValidator.validateSourceRecord( // 调用ImportSourceRecordValidator的静态方法验证源记录，传入分区键、聚类键、列名、源记录、是否所有列必填标志和表元数据
            partitionKeyNames, clusteringKeyNames, columnNames, sourceRecord, true, mockMetadata); // 参数：分区键集合、聚类键集合、列名集合、源记录JSON节点、必填模式标志、表元数据对象
    Assertions.assertTrue(result.getColumnsWithErrors().isEmpty()); // 断言验证结果中的错误列集合为空，验证有效数据在必填模式下也应该没有错误
  } // 测试方法结束

  @Test // JUnit5测试注解，标记下面的方法为测试方法
  void // 测试方法的返回类型为void
      validateSourceRecord_withInValidPartitionKey_shouldReturnValidImportSourceRecordValidationResultWithErrors() { // 测试方法名描述：使用无效分区键验证源记录时，应返回包含错误的验证结果
    Set<String> partitionKeyNames = new HashSet<>(); // 创建新的空哈希集合，用于模拟无效的分区键配置
    partitionKeyNames.add("id1"); // 向分区键集合中添加一个不存在的键名"id1"，模拟无效的分区键场景
    Set<String> clusteringKeyNames = mockMetadata.getClusteringKeyNames(); // 从模拟表元数据中获取聚类键名称集合，用于验证源记录的聚类键
    Set<String> columnNames = mockMetadata.getColumnNames(); // 从模拟表元数据中获取所有列名集合，用于验证源记录的完整性
    JsonNode sourceRecord = UnitTestUtils.getOutputDataWithoutMetadata(); // 使用工具类获取不包含元数据的输出数据作为源记录，用于测试验证逻辑
    ImportSourceRecordValidationResult result = // 声明验证结果变量，用于存储验证方法的返回值
        ImportSourceRecordValidator.validateSourceRecord( // 调用ImportSourceRecordValidator的静态方法验证源记录，传入无效的分区键配置
            partitionKeyNames, clusteringKeyNames, columnNames, sourceRecord, false, mockMetadata); // 参数：无效的分区键集合、聚类键集合、列名集合、源记录JSON节点、非必填模式标志、表元数据对象
    Assertions.assertFalse(result.getColumnsWithErrors().isEmpty()); // 断言验证结果中的错误列集合不为空，验证无效分区键应该产生错误
  } // 测试方法结束

  @Test // JUnit5测试注解，标记下面的方法为测试方法
  void // 测试方法的返回类型为void
      validateSourceRecord_withInValidPartitionKeyWithAllColumnsRequired_shouldReturnValidImportSourceRecordValidationResultWithErrors() { // 测试方法名描述：使用无效分区键且所有列必填时验证源记录，应返回包含错误的验证结果
    Set<String> partitionKeyNames = new HashSet<>(); // 创建新的空哈希集合，用于模拟无效的分区键配置
    partitionKeyNames.add("id1"); // 向分区键集合中添加一个不存在的键名"id1"，模拟无效的分区键场景
    Set<String> clusteringKeyNames = mockMetadata.getClusteringKeyNames(); // 从模拟表元数据中获取聚类键名称集合，用于验证源记录的聚类键
    Set<String> columnNames = mockMetadata.getColumnNames(); // 从模拟表元数据中获取所有列名集合，用于验证源记录的完整性
    JsonNode sourceRecord = UnitTestUtils.getOutputDataWithoutMetadata(); // 使用工具类获取不包含元数据的输出数据作为源记录，用于测试验证逻辑
    ImportSourceRecordValidationResult result = // 声明验证结果变量，用于存储验证方法的返回值
        ImportSourceRecordValidator.validateSourceRecord( // 调用ImportSourceRecordValidator的静态方法验证源记录，传入无效的分区键配置和必填模式
            partitionKeyNames, clusteringKeyNames, columnNames, sourceRecord, true, mockMetadata); // 参数：无效的分区键集合、聚类键集合、列名集合、源记录JSON节点、必填模式标志、表元数据对象
    Assertions.assertFalse(result.getColumnsWithErrors().isEmpty()); // 断言验证结果中的错误列集合不为空，验证无效分区键在必填模式下应该产生错误
    Assertions.assertEquals(1, result.getErrorMessages().size()); // 断言错误消息列表的大小为1，验证应该只有一个错误消息
  } // 测试方法结束

  @Test // JUnit5测试注解，标记下面的方法为测试方法
  void // 测试方法的返回类型为void
      validateSourceRecord_withInValidClusteringKey_shouldReturnValidImportSourceRecordValidationResultWithErrors() { // 测试方法名描述：使用无效聚类键验证源记录时，应返回包含错误的验证结果
    Set<String> partitionKeyNames = mockMetadata.getPartitionKeyNames(); // 从模拟表元数据中获取分区键名称集合，用于验证源记录的分区键
    Set<String> clusteringKeyNames = new HashSet<>(); // 创建新的空哈希集合，用于模拟无效的聚类键配置
    clusteringKeyNames.add("id1"); // 向聚类键集合中添加一个不存在的键名"id1"，模拟无效的聚类键场景
    Set<String> columnNames = mockMetadata.getColumnNames(); // 从模拟表元数据中获取所有列名集合，用于验证源记录的完整性
    JsonNode sourceRecord = UnitTestUtils.getOutputDataWithoutMetadata(); // 使用工具类获取不包含元数据的输出数据作为源记录，用于测试验证逻辑
    ImportSourceRecordValidationResult result = // 声明验证结果变量，用于存储验证方法的返回值
        ImportSourceRecordValidator.validateSourceRecord( // 调用ImportSourceRecordValidator的静态方法验证源记录，传入无效的聚类键配置
            partitionKeyNames, clusteringKeyNames, columnNames, sourceRecord, false, mockMetadata); // 参数：分区键集合、无效的聚类键集合、列名集合、源记录JSON节点、非必填模式标志、表元数据对象
    Assertions.assertFalse(result.getColumnsWithErrors().isEmpty()); // 断言验证结果中的错误列集合不为空，验证无效聚类键应该产生错误
    Assertions.assertEquals( // 断言验证结果中的第一个错误消息与预期的缺失聚类键错误消息相等
        DataLoaderError.MISSING_CLUSTERING_KEY_COLUMN.buildMessage("id1"), // 构建预期的缺失聚类键错误消息，指定缺失的列名为"id1"
        result.getErrorMessages().get(0)); // 获取验证结果中的第一个错误消息进行比对
  } // 测试方法结束
} // 类定义结束
