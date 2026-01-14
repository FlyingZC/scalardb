package com.scalar.db.dataloader.core.dataexport.validation;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.scalar.db.api.TableMetadata;
import com.scalar.db.dataloader.core.DataLoaderError;
import com.scalar.db.dataloader.core.FileFormat;
import com.scalar.db.dataloader.core.ScanRange;
import com.scalar.db.dataloader.core.dataexport.ExportOptions;
import com.scalar.db.io.DataType;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.Key;
import com.scalar.db.io.TextColumn;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ExportOptionsValidatorTest { // 导出选项验证器的单元测试类，用于测试ExportOptionsValidator的各种验证逻辑，包括分区键完整性校验、投影列有效性校验、聚类键顺序校验等

  private TableMetadata singlePkCkMetadata; // 单分区键单聚类键的表元数据，用于测试简单场景下的验证逻辑
  private TableMetadata multiplePkCkMetadata; // 多分区键多聚类键的表元数据，用于测试复杂场景下的验证逻辑
  private List<String> projectedColumns; // 投影列列表，用于测试导出时指定的列是否存在于表结构中

  @BeforeEach // 在每个测试方法执行前初始化测试数据，创建不同类型的表元数据和投影列
  void setup() { // 测试初始化方法，为每个测试用例准备必要的测试数据
    singlePkCkMetadata = createMockMetadata(1, 1); // 创建包含1个分区键和1个聚类键的模拟表元数据
    multiplePkCkMetadata = createMockMetadata(2, 2); // 创建包含2个分区键和2个聚类键的模拟表元数据
    projectedColumns = createProjectedColumns(); // 创建测试用的投影列列表
  }

  private TableMetadata createMockMetadata(int pkCount, int ckCount) { // 创建模拟表元数据的辅助方法，根据指定的分区键和聚类键数量构建TableMetadata对象
    TableMetadata.Builder builder = TableMetadata.newBuilder(); // 创建TableMetadata构建器，用于逐步构建表元数据

    // Add partition keys
    for (int i = 1; i <= pkCount; i++) { // 循环添加指定数量的分区键列
      builder.addColumn("pk" + i, DataType.INT); // 向表结构中添加分区键列，列名为pk1、pk2等，数据类型为INT
      builder.addPartitionKey("pk" + i); // 将该列标记为分区键，用于数据分片和路由
    }

    // Add clustering keys
    for (int i = 1; i <= ckCount; i++) { // 循环添加指定数量的聚类键列
      builder.addColumn("ck" + i, DataType.TEXT); // 向表结构中添加聚类键列，列名为ck1、ck2等，数据类型为TEXT
      builder.addClusteringKey("ck" + i); // 将该列标记为聚类键，用于在分区内排序数据
    }

    return builder.build(); // 构建并返回完整的TableMetadata对象
  }

  private List<String> createProjectedColumns() { // 创建测试用的投影列列表的辅助方法
    List<String> columns = new ArrayList<>(); // 创建ArrayList用于存储投影列名称
    columns.add("pk1"); // 添加第一个投影列pk1，用于测试导出时是否包含该列
    columns.add("ck1"); // 添加第二个投影列ck1，用于测试导出时是否包含该列
    return columns; // 返回包含pk1和ck1的投影列列表
  }

  @Test // 测试方法注解，标记该方法为JUnit测试用例
  void validate_withValidExportOptionsForSinglePkCk_ShouldNotThrowException() // 测试场景：使用有效的单分区键单聚类键导出选项时，验证器不应抛出异常
      throws ExportOptionsValidationException { // 声明可能抛出ExportOptionsValidationException异常

    Key partitionKey = Key.newBuilder().add(IntColumn.of("pk1", 1)).build(); // 创建包含单个分区键pk1且值为1的Key对象，符合单分区键表的要求

    ExportOptions exportOptions = // 创建导出选项对象，配置命名空间、表名、分区键、文件格式等参数
        ExportOptions.builder("test", "sample", partitionKey, FileFormat.JSON) // 使用构建器模式创建ExportOptions，指定命名空间为test、表名为sample、分区键为partitionKey、文件格式为JSON
            .projectionColumns(projectedColumns) // 设置投影列列表，指定导出时只包含pk1和ck1两列
            .scanRange(new ScanRange(null, null, false, false)) // 设置扫描范围为全表扫描，起始和结束聚类键均为null，不包含边界
            .build(); // 构建ExportOptions对象

    ExportOptionsValidator.validate(exportOptions, singlePkCkMetadata); // 调用验证器对导出选项进行验证，预期不会抛出任何异常
  }

  @Test // 测试方法注解，标记该方法为JUnit测试用例
  void validate_withValidExportOptionsForMultiplePkCk_ShouldNotThrowException() // 测试场景：使用有效的多分区键多聚类键导出选项时，验证器不应抛出异常
      throws ExportOptionsValidationException { // 声明可能抛出ExportOptionsValidationException异常

    Key partitionKey = // 创建包含两个分区键的Key对象，pk1值为1，pk2值为2，符合多分区键表的要求
        Key.newBuilder().add(IntColumn.of("pk1", 1)).add(IntColumn.of("pk2", 2)).build(); // 使用构建器模式创建Key，依次添加pk1和pk2两个分区键列

    ExportOptions exportOptions = // 创建导出选项对象，配置命名空间、表名、多重分区键、文件格式等参数
        ExportOptions.builder("test", "sample", partitionKey, FileFormat.JSON) // 使用构建器模式创建ExportOptions，指定命名空间为test、表名为sample、分区键为包含pk1和pk2的partitionKey、文件格式为JSON
            .projectionColumns(projectedColumns) // 设置投影列列表，指定导出时只包含pk1和ck1两列
            .scanRange(new ScanRange(null, null, false, false)) // 设置扫描范围为全表扫描，起始和结束聚类键均为null，不包含边界
            .build(); // 构建ExportOptions对象

    ExportOptionsValidator.validate(exportOptions, multiplePkCkMetadata); // 调用验证器对导出选项进行验证，预期不会抛出任何异常
  }

  @Test // 测试方法注解，标记该方法为JUnit测试用例
  void validate_withIncompletePartitionKeyForSinglePk_ShouldThrowException() { // 测试场景：单分区键表的分区键不完整时，验证器应抛出异常
    Key incompletePartitionKey = Key.newBuilder().build(); // 创建一个空的Key对象，不包含任何分区键列，模拟不完整的分区键

    ExportOptions exportOptions = // 创建导出选项对象，使用不完整的分区键
        ExportOptions.builder("test", "sample", incompletePartitionKey, FileFormat.JSON).build(); // 使用构建器模式创建ExportOptions，指定命名空间为test、表名为sample、分区键为空的incompletePartitionKey、文件格式为JSON

    assertThatThrownBy(() -> ExportOptionsValidator.validate(exportOptions, singlePkCkMetadata)) // 使用AssertJ断言库验证调用validate方法时会抛出异常
        .isInstanceOf(ExportOptionsValidationException.class) // 验证抛出的异常类型为ExportOptionsValidationException
        .hasMessage( // 验证异常消息内容
            DataLoaderError.INCOMPLETE_PARTITION_KEY.buildMessage( // 使用DataLoaderError构建不完整分区键的错误消息
                singlePkCkMetadata.getPartitionKeyNames())); // 传入表的实际分区键名称列表，错误消息会提示缺少的分区键
  }

  @Test // 测试方法注解，标记该方法为JUnit测试用例
  void validate_withIncompletePartitionKeyForMultiplePks_ShouldThrowException() { // 测试场景：多分区键表的分区键不完整时，验证器应抛出异常
    Key incompletePartitionKey = Key.newBuilder().add(IntColumn.of("pk1", 1)).build(); // 创建只包含pk1的Key对象，缺少pk2，模拟不完整的分区键

    ExportOptions exportOptions = // 创建导出选项对象，使用不完整的分区键
        ExportOptions.builder("test", "sample", incompletePartitionKey, FileFormat.JSON).build(); // 使用构建器模式创建ExportOptions，指定命名空间为test、表名为sample、分区键为只包含pk1的incompletePartitionKey、文件格式为JSON

    assertThatThrownBy(() -> ExportOptionsValidator.validate(exportOptions, multiplePkCkMetadata)) // 使用AssertJ断言库验证调用validate方法时会抛出异常
        .isInstanceOf(ExportOptionsValidationException.class) // 验证抛出的异常类型为ExportOptionsValidationException
        .hasMessage( // 验证异常消息内容
            DataLoaderError.INCOMPLETE_PARTITION_KEY.buildMessage( // 使用DataLoaderError构建不完整分区键的错误消息
                multiplePkCkMetadata.getPartitionKeyNames())); // 传入表的实际分区键名称列表[pk1, pk2]，错误消息会提示缺少pk2
  }

  @Test // 测试方法注解，标记该方法为JUnit测试用例
  void validate_withInvalidProjectionColumn_ShouldThrowException() { // 测试场景：投影列包含无效列名时，验证器应抛出异常
    ExportOptions exportOptions = // 创建导出选项对象，使用无效的投影列名
        ExportOptions.builder( // 使用构建器模式创建ExportOptions
                "test", // 指定命名空间为test
                "sample", // 指定表名为sample
                Key.newBuilder().add(IntColumn.of("pk1", 1)).build(), // 创建有效的分区键，包含pk1且值为1
                FileFormat.JSON) // 指定文件格式为JSON
            .projectionColumns(Collections.singletonList("invalid_column")) // 设置投影列列表，包含一个不存在的列名invalid_column
            .build(); // 构建ExportOptions对象

    assertThatThrownBy(() -> ExportOptionsValidator.validate(exportOptions, singlePkCkMetadata)) // 使用AssertJ断言库验证调用validate方法时会抛出异常
        .isInstanceOf(ExportOptionsValidationException.class) // 验证抛出的异常类型为ExportOptionsValidationException
        .hasMessage(DataLoaderError.INVALID_PROJECTION.buildMessage("invalid_column")); // 验证异常消息内容，提示invalid_column不是有效的投影列
  }

  @Test // 测试方法注解，标记该方法为JUnit测试用例
  void validate_withInvalidClusteringKeyInScanRange_ShouldThrowException() { // 测试场景：扫描范围中包含无效的聚类键时，验证器应抛出异常
    ScanRange scanRange = // 创建扫描范围对象，包含无效的聚类键
        new ScanRange( // 创建ScanRange对象，指定起始和结束聚类键
            Key.newBuilder().add(TextColumn.of("invalid_ck", "value")).build(), // 起始聚类键使用不存在的列名invalid_ck，违反聚类键顺序要求
            Key.newBuilder().add(TextColumn.of("ck1", "value")).build(), // 结束聚类键使用有效的列名ck1
            false, // 起始聚类键不包含边界
            false); // 结束聚类键不包含边界

    ExportOptions exportOptions = // 创建导出选项对象，使用包含无效聚类键的扫描范围
        ExportOptions.builder("test", "sample", createValidPartitionKey(), FileFormat.JSON) // 使用构建器模式创建ExportOptions，指定命名空间、表名、有效的分区键和文件格式
            .scanRange(scanRange) // 设置扫描范围为包含无效聚类键的scanRange
            .build(); // 构建ExportOptions对象

    assertThatThrownBy(() -> ExportOptionsValidator.validate(exportOptions, singlePkCkMetadata)) // 使用AssertJ断言库验证调用validate方法时会抛出异常
        .isInstanceOf(ExportOptionsValidationException.class) // 验证抛出的异常类型为ExportOptionsValidationException
        .hasMessage(DataLoaderError.CLUSTERING_KEY_ORDER_MISMATCH.buildMessage("[ck1]")); // 验证异常消息内容，提示聚类键顺序不匹配，期望的聚类键顺序为[ck1]
  }

  @Test // 测试方法注解，标记该方法为JUnit测试用例
  void validate_withInvalidPartitionKeyOrder_ShouldThrowException() { // 测试场景：分区键顺序不正确时，验证器应抛出异常
    // Partition key names are expected to be "pk1", "pk2"
    LinkedHashSet<String> partitionKeyNames = new LinkedHashSet<>(); // 创建LinkedHashSet用于存储期望的分区键顺序，保持插入顺序
    partitionKeyNames.add("pk1"); // 添加第一个分区键名称pk1，期望它是第一个分区键
    partitionKeyNames.add("pk2"); // 添加第二个分区键名称pk2，期望它是第二个分区键

    // Create a partition key with reversed order, expecting an error
    Key invalidPartitionKey = // 创建顺序错误的分区键对象，用于测试验证器是否能检测出顺序错误
        Key.newBuilder() // 使用构建器模式创建Key
            .add(IntColumn.of("pk2", 2)) // Incorrect order - 先添加pk2，顺序错误
            .add(IntColumn.of("pk1", 1)) // Incorrect order - 后添加pk1，顺序错误
            .build(); // 构建Key对象

    ExportOptions exportOptions = // 创建导出选项对象，使用顺序错误的分区键
        ExportOptions.builder("test", "sample", invalidPartitionKey, FileFormat.JSON) // 使用构建器模式创建ExportOptions，指定命名空间、表名、顺序错误的分区键和文件格式
            .projectionColumns(projectedColumns) // 设置投影列列表
            .scanRange(new ScanRange(null, null, false, false)) // 设置扫描范围为全表扫描
            .build(); // 构建ExportOptions对象

    // Verify that the validator throws the correct exception
    assertThatThrownBy(() -> ExportOptionsValidator.validate(exportOptions, multiplePkCkMetadata)) // 使用AssertJ断言库验证调用validate方法时会抛出异常
        .isInstanceOf(ExportOptionsValidationException.class) // 验证抛出的异常类型为ExportOptionsValidationException
        .hasMessage(DataLoaderError.PARTITION_KEY_ORDER_MISMATCH.buildMessage(partitionKeyNames)); // 验证异常消息内容，提示分区键顺序不匹配，期望的顺序为[pk1, pk2]
  }

  private Key createValidPartitionKey() { // 创建有效分区键的辅助方法，用于测试中快速构建符合要求的分区键
    return Key.newBuilder().add(IntColumn.of("pk1", 1)).build(); // 创建包含pk1且值为1的Key对象，返回给调用者使用
  }
}