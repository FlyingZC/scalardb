package com.scalar.db.storage.jdbc; // 定义测试类所在的包路径，属于JDBC存储模块的测试包

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于验证测试结果
import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ的代码执行断言，用于验证代码是否抛出异常
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言，用于验证是否抛出特定异常
import static org.mockito.Mockito.mock; // 导入Mockito的mock静态方法，用于创建模拟对象
import static org.mockito.Mockito.when; // 导入Mockito的when静态方法，用于设置模拟对象的行为

import com.scalar.db.api.ConditionBuilder; // 导入条件构建器，用于构建查询条件
import com.scalar.db.api.Scan; // 导入扫描操作接口，用于定义扫描查询
import com.scalar.db.api.Scan.Ordering.Order; // 导入排序枚举，用于指定排序方向（升序或降序）
import com.scalar.db.api.ScanAll; // 导入全表扫描操作类，用于执行全表扫描查询
import com.scalar.db.api.Selection.Conjunction; // 导入连接条件，用于表示逻辑AND条件
import com.scalar.db.api.TableMetadata; // 导入表元数据接口，用于描述表的结构信息
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义支持的数据类型
import java.util.Arrays; // 导入Java工具类Arrays，用于数组操作
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于自动创建模拟对象
import org.mockito.MockitoAnnotations; // 导入MockitoAnnotations，用于初始化Mock注解

class RdbEngineOracleTest { // Oracle数据库引擎测试类，用于测试RdbEngineOracle的各种行为和特性
  @Mock private ScanAll scanAll; // 使用Mock注解创建ScanAll模拟对象，用于模拟全表扫描操作
  @Mock private TableMetadata metadata; // 使用Mock注解创建TableMetadata模拟对象，用于模拟表元数据
  private RdbEngineOracle rdbEngineOracle; // 声明Oracle数据库引擎实例，用于测试其方法

  @BeforeEach // JUnit5注解，标记在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 测试设置方法，用于初始化测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化Mock注解，自动创建并注入所有@Mock标注的模拟对象
    rdbEngineOracle = new RdbEngineOracle(); // 创建Oracle数据库引擎实例，用于后续测试
  }

  @Test // JUnit5注解，标记这是一个测试方法
  void createTableInternalSqlsAfterCreateTable_GivenSameClusteringOrders_ShouldNotCreateIndex() { // 测试方法：验证当聚类键顺序与表定义一致时，创建表后不应创建额外索引
    // Arrange // 准备阶段：设置测试数据和模拟对象
    RdbEngineStrategy rdbEngine = new RdbEngineOracle(); // 创建Oracle数据库引擎策略实例
    TableMetadata metadata = // 创建表元数据，定义包含分区键和两个聚类键的表结构
        TableMetadata.newBuilder() // 使用构建器模式创建表元数据
            .addPartitionKey("pk") // 添加分区键"pk"
            .addClusteringKey("ck1", Order.ASC) // 添加聚类键"ck1"，设置为升序
            .addClusteringKey("ck2", Order.DESC) // 添加聚类键"ck2"，设置为降序
            .addColumn("pk", DataType.INT) // 添加列"pk"，数据类型为INT
            .addColumn("ck1", DataType.INT) // 添加列"ck1"，数据类型为INT
            .addColumn("ck2", DataType.INT) // 添加列"ck2"，数据类型为INT
            .build(); // 构建表元数据对象

    // Act // 执行阶段：调用被测试的方法
    String[] sqls = // 调用引擎方法，获取创建表后需要执行的SQL语句数组
        rdbEngine.createTableInternalSqlsAfterCreateTable( // 调用创建表后的内部SQL生成方法
            false, "myschema", "mytable", metadata, false); // 参数：不强制聚类顺序、schema名、表名、元数据、不包含外部表

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(sqls).hasSize(1); // 验证返回的SQL数组只包含1条语句，即没有创建索引
    assertThat(sqls[0]).startsWith("ALTER TABLE "); // 验证第一条SQL是ALTER TABLE语句，用于修改表属性而非创建索引
  }

  @Test // JUnit5注解，标记这是一个测试方法
  void createTableInternalSqlsAfterCreateTable_GivenDifferentClusteringOrders_ShouldCreateIndex() { // 测试方法：验证当聚类键顺序与表定义不一致时，创建表后应创建唯一索引
    // Arrange // 准备阶段：设置测试数据和模拟对象
    RdbEngineStrategy rdbEngine = new RdbEngineOracle(); // 创建Oracle数据库引擎策略实例
    TableMetadata metadata = // 创建表元数据，定义包含分区键和两个聚类键的表结构
        TableMetadata.newBuilder() // 使用构建器模式创建表元数据
            .addPartitionKey("pk") // 添加分区键"pk"
            .addClusteringKey("ck1", Order.ASC) // 添加聚类键"ck1"，设置为升序
            .addClusteringKey("ck2", Order.DESC) // 添加聚类键"ck2"，设置为降序
            .addColumn("pk", DataType.INT) // 添加列"pk"，数据类型为INT
            .addColumn("ck1", DataType.INT) // 添加列"ck1"，数据类型为INT
            .addColumn("ck2", DataType.INT) // 添加列"ck2"，数据类型为INT
            .build(); // 构建表元数据对象

    // Act // 执行阶段：调用被测试的方法
    String[] sqls = // 调用引擎方法，获取创建表后需要执行的SQL语句数组
        rdbEngine.createTableInternalSqlsAfterCreateTable( // 调用创建表后的内部SQL生成方法
            true, "myschema", "mytable", metadata, false); // 参数：强制聚类顺序、schema名、表名、元数据、不包含外部表

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(sqls).hasSize(2); // 验证返回的SQL数组包含2条语句
    assertThat(sqls[0]).startsWith("ALTER TABLE "); // 验证第一条SQL是ALTER TABLE语句
    assertThat(sqls[1]).startsWith("CREATE UNIQUE INDEX "); // 验证第二条SQL是创建唯一索引语句，用于强制聚类顺序
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void // 测试方法：验证当跨分区扫描包含BLOB列排序时，应抛出不支持异常
      throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported_WithBlobOrdering_ShouldThrowException() {
    // Arrange // 准备阶段：设置测试数据和模拟对象
    Scan.Ordering blobOrdering = Scan.Ordering.asc("blob_column"); // 创建BLOB列的升序排序条件
    Scan.Ordering intOrdering = Scan.Ordering.desc("int_column"); // 创建INT列的降序排序条件

    when(scanAll.getOrderings()).thenReturn(Arrays.asList(intOrdering, blobOrdering)); // 设置模拟对象返回的排序条件列表，包含INT和BLOB列排序
    when(metadata.getColumnDataType("blob_column")).thenReturn(DataType.BLOB); // 设置模拟对象返回"blob_column"的数据类型为BLOB
    when(metadata.getColumnDataType("int_column")).thenReturn(DataType.INT); // 设置模拟对象返回"int_column"的数据类型为INT

    // Act & Assert // 执行和断言阶段：验证方法调用是否抛出预期异常
    assertThatThrownBy( // 验证执行lambda表达式时抛出异常
            () -> // lambda表达式：调用被测试的方法
                rdbEngineOracle.throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported( // 调用方法检查跨分区扫描的BLOB列排序
                    scanAll, metadata)) // 传入扫描操作和元数据对象
        .isInstanceOf(UnsupportedOperationException.class) // 验证抛出的异常类型为UnsupportedOperationException
        .hasMessageContaining("blob_column"); // 验证异常消息包含"blob_column"，指明不支持的列名
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void // 测试方法：验证当跨分区扫描不包含BLOB列排序时，不应抛出异常
      throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported_WithoutBlobOrdering_ShouldNotThrowException() {
    // Arrange // 准备阶段：设置测试数据和模拟对象
    Scan.Ordering intOrdering = Scan.Ordering.asc("int_column"); // 创建INT列的升序排序条件
    Scan.Ordering textOrdering = Scan.Ordering.desc("text_column"); // 创建TEXT列的降序排序条件

    when(scanAll.getOrderings()).thenReturn(Arrays.asList(intOrdering, textOrdering)); // 设置模拟对象返回的排序条件列表，只包含INT和TEXT列排序
    when(metadata.getColumnDataType("int_column")).thenReturn(DataType.INT); // 设置模拟对象返回"int_column"的数据类型为INT
    when(metadata.getColumnDataType("text_column")).thenReturn(DataType.TEXT); // 设置模拟对象返回"text_column"的数据类型为TEXT

    // Act & Assert // 执行和断言阶段：验证方法调用不抛出任何异常
    assertThatCode( // 验证执行lambda表达式时不抛出异常
            () -> // lambda表达式：调用被测试的方法
                rdbEngineOracle.throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported( // 调用方法检查跨分区扫描的BLOB列排序
                    scanAll, metadata)) // 传入扫描操作和元数据对象
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void // 测试方法：验证当跨分区扫描没有任何排序条件时，不应抛出异常
      throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported_WithNoOrderings_ShouldNotThrowException() {
    // Arrange // 准备阶段：设置测试数据和模拟对象
    when(scanAll.getOrderings()).thenReturn(Arrays.asList()); // 设置模拟对象返回空的排序条件列表

    // Act & Assert // 执行和断言阶段：验证方法调用不抛出任何异常
    assertThatCode( // 验证执行lambda表达式时不抛出异常
            () -> // lambda表达式：调用被测试的方法
                rdbEngineOracle.throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported( // 调用方法检查跨分区扫描的BLOB列排序
                    scanAll, metadata)) // 传入扫描操作和元数据对象
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void // 测试方法：验证当跨分区扫描包含多个BLOB列排序时，应对第一个BLOB列抛出异常
      throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported_WithMultipleBlobOrderings_ShouldThrowForFirst() {
    // Arrange // 准备阶段：设置测试数据和模拟对象
    Scan.Ordering blobOrdering1 = Scan.Ordering.asc("blob_column1"); // 创建第一个BLOB列的升序排序条件
    Scan.Ordering blobOrdering2 = Scan.Ordering.desc("blob_column2"); // 创建第二个BLOB列的降序排序条件

    when(scanAll.getOrderings()).thenReturn(Arrays.asList(blobOrdering1, blobOrdering2)); // 设置模拟对象返回包含两个BLOB列排序的列表
    when(metadata.getColumnDataType("blob_column1")).thenReturn(DataType.BLOB); // 设置模拟对象返回"blob_column1"的数据类型为BLOB
    when(metadata.getColumnDataType("blob_column2")).thenReturn(DataType.BLOB); // 设置模拟对象返回"blob_column2"的数据类型为BLOB

    // Act & Assert // 执行和断言阶段：验证方法调用是否抛出预期异常
    assertThatThrownBy( // 验证执行lambda表达式时抛出异常
            () -> // lambda表达式：调用被测试的方法
                rdbEngineOracle.throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported( // 调用方法检查跨分区扫描的BLOB列排序
                    scanAll, metadata)) // 传入扫描操作和元数据对象
        .isInstanceOf(UnsupportedOperationException.class) // 验证抛出的异常类型为UnsupportedOperationException
        .hasMessageContaining("blob_column1"); // 验证异常消息包含第一个BLOB列名"blob_column1"
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void throwIfConjunctionsColumnNotSupported_WithoutBlobCondition_ShouldNotThrowException() { // 测试方法：验证当连接条件不包含BLOB列时，不应抛出异常
    // Arrange // 准备阶段：设置测试数据和模拟对象
    TableMetadata metadata = mock(TableMetadata.class); // 创建表元数据模拟对象
    java.util.Set<Conjunction> conjunctions = // 创建连接条件集合
        java.util.Collections.singleton( // 创建单元素集合
            Conjunction.of( // 创建连接条件，包含两个AND条件
                ConditionBuilder.column("int_column").isEqualToInt(10), // 第一个条件：int_column等于10
                ConditionBuilder.column("text_column").isEqualToText("value"))); // 第二个条件：text_column等于"value"

    when(metadata.getColumnDataType("int_column")).thenReturn(DataType.INT); // 设置模拟对象返回"int_column"的数据类型为INT
    when(metadata.getColumnDataType("text_column")).thenReturn(DataType.TEXT); // 设置模拟对象返回"text_column"的数据类型为TEXT

    // Act & Assert // 执行和断言阶段：验证方法调用不抛出任何异常
    assertThatCode( // 验证执行lambda表达式时不抛出异常
            () -> rdbEngineOracle.throwIfConjunctionsColumnNotSupported(conjunctions, metadata)) // lambda表达式：调用被测试的方法检查连接条件列的支持性
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void throwIfConjunctionsColumnNotSupported_WithNoConditions_ShouldNotThrowException() { // 测试方法：验证当没有连接条件时，不应抛出异常
    // Arrange // 准备阶段：设置测试数据和模拟对象
    TableMetadata metadata = mock(TableMetadata.class); // 创建表元数据模拟对象

    // Act & Assert // 执行和断言阶段：验证方法调用不抛出任何异常
    assertThatCode( // 验证执行lambda表达式时不抛出异常
            () -> // lambda表达式：调用被测试的方法
                rdbEngineOracle.throwIfConjunctionsColumnNotSupported( // 调用方法检查连接条件列的支持性
                    java.util.Collections.emptySet(), metadata)) // 传入空的条件集合和元数据对象
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void // 测试方法：验证当连接条件包含BLOB列时，应抛出不支持异常
      throwIfConjunctionsColumnNotSupported_WithMixedConditions_ShouldThrowWhenBlobPresent() {
    // Arrange // 准备阶段：设置测试数据和模拟对象
    TableMetadata metadata = mock(TableMetadata.class); // 创建表元数据模拟对象
    java.util.Set<Conjunction> conjunctions = // 创建连接条件集合
        java.util.Collections.singleton( // 创建单元素集合
            Conjunction.of( // 创建连接条件，包含三个AND条件
                ConditionBuilder.column("int_column").isGreaterThanInt(100), // 第一个条件：int_column大于100
                ConditionBuilder.column("blob_column").isNotEqualToBlob(new byte[] {5, 6}), // 第二个条件：blob_column不等于字节数组{5,6}，这是不支持的BLOB条件
                ConditionBuilder.column("text_column").isEqualToText("test"))); // 第三个条件：text_column等于"test"

    when(metadata.getColumnDataType("int_column")).thenReturn(DataType.INT); // 设置模拟对象返回"int_column"的数据类型为INT
    when(metadata.getColumnDataType("blob_column")).thenReturn(DataType.BLOB); // 设置模拟对象返回"blob_column"的数据类型为BLOB
    when(metadata.getColumnDataType("text_column")).thenReturn(DataType.TEXT); // 设置模拟对象返回"text_column"的数据类型为TEXT

    // Act & Assert // 执行和断言阶段：验证方法调用是否抛出预期异常
    assertThatThrownBy( // 验证执行lambda表达式时抛出异常
            () -> rdbEngineOracle.throwIfConjunctionsColumnNotSupported(conjunctions, metadata)) // lambda表达式：调用被测试的方法检查连接条件列的支持性
        .isInstanceOf(UnsupportedOperationException.class) // 验证抛出的异常类型为UnsupportedOperationException
        .hasMessageContaining("blob_column"); // 验证异常消息包含"blob_column"，指明不支持的列名
  }
}