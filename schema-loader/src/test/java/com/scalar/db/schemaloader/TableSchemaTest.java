package com.scalar.db.schemaloader;

import static org.mockito.Mockito.when;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.DataType;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class TableSchemaTest { // 测试类，用于验证TableSchema类的各种功能，包括选项构建、元数据构建、异常处理等

  @Mock private JsonObject tableDefinition; // 模拟的JsonObject对象，用于表示表定义的JSON结构
  private TableSchema tableSchema; // 被测试的TableSchema实例

  @BeforeEach
  public void setUp() throws Exception { // 测试方法执行前的初始化方法，用于初始化Mock对象
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，并自动关闭Mock对象
  }

  @Test
  public void buildOptions_OptionsMapFromTableDefinitionAndOptionsGiven_ShouldReturnMergedMap() { // 测试方法：验证当提供了表定义和选项映射时，buildOptions方法能正确合并两个选项映射
    // Arrange
    Map<String, String> options = // 创建一个手动提供的选项映射，包含两个键值对
        ImmutableMap.<String, String>builder().put("mo1", "vmo1").put("mo2", "vmo2").build();
    Map<String, String> expectedOptions = new HashMap<>(options); // 创建期望的选项映射，先复制手动选项
    expectedOptions.put("to1", "vto1"); // 添加从表定义中提取的第一个选项
    expectedOptions.put("to2", "vto2"); // 添加从表定义中提取的第二个选项

    tableSchema = new TableSchema(ImmutableSet.<String>builder().add("traveled1").build()); // 创建TableSchema实例，指定需要从表定义中提取的选项名称

    when(tableDefinition.entrySet()) // 模拟tableDefinition的entrySet方法返回预定义的键值对
        .thenReturn(
            ImmutableMap.<String, JsonElement>builder()
                .put("traveled1", new JsonPrimitive("vtl1")) // 添加需要提取的选项
                .put("to1", new JsonPrimitive("vto1")) // 添加第一个表定义选项
                .put("to2", new JsonPrimitive("vto2")) // 添加第二个表定义选项
                .build()
                .entrySet());

    // Act
    Map<String, String> actual = tableSchema.buildOptions(tableDefinition, options); // 调用buildOptions方法，合并表定义选项和手动选项

    // Assert
    Assertions.assertThat(actual).isEqualTo(expectedOptions); // 验证实际返回的选项映射与期望的选项映射相等
  }

  @Test
  public void
      buildTableMetadata_MissingPartitionKeyInTableDefinition_ShouldThrowIllegalArgumentException() { // 测试方法：验证当表定义中缺少partition-key时，buildTableMetadata方法抛出IllegalArgumentException
    // Arrange
    when(tableDefinition.keySet()) // 模拟tableDefinition的keySet方法返回不包含partition-key的键集合
        .thenReturn(ImmutableSet.<String>builder().add("clustering-key").add("columns").build());
    tableSchema = new TableSchema(); // 创建TableSchema实例

    // Act Assert
    Assertions.assertThatThrownBy(() -> tableSchema.buildTableMetadata("ns.tbl", tableDefinition)) // 验证调用buildTableMetadata方法时抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void
      buildTableMetadata_InvalidClusteringKeyInTableDefinition_ShouldThrowIllegalArgumentException() { // 测试方法：验证当表定义中的clustering-key格式无效时，构造函数抛出IllegalArgumentException
    // Arrange
    String tableDefinitionJson = // 创建包含无效clustering-key格式的JSON字符串
        "{\"transaction\": false,"
            + "\"partition-key\": [\"c1\"],"
            + "\"clustering-key\": [\"c2 invalid format\"]}";
    JsonObject invalidTableDefinition = // 解析JSON字符串为JsonObject
        JsonParser.parseString(tableDefinitionJson).getAsJsonObject();

    // Act Assert
    Assertions.assertThatThrownBy( // 验证构造TableSchema时抛出IllegalArgumentException
            () -> new TableSchema("ns.tb", invalidTableDefinition, Collections.emptyMap()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void
      buildTableMetadata_InvalidOrderOfClusteringKeyInTableDefinition_ShouldThrowIllegalArgumentException() { // 测试方法：验证当表定义中的clustering-key排序格式无效时，构造函数抛出IllegalArgumentException
    // Arrange
    String tableDefinitionJson = // 创建包含无效排序格式的clustering-key的JSON字符串
        "{\"transaction\": false,"
            + "\"partition-key\": [\"c1\"],"
            + "\"clustering-key\": [\"c2 invalid_order\"]}";
    JsonObject invalidTableDefinition = // 解析JSON字符串为JsonObject
        JsonParser.parseString(tableDefinitionJson).getAsJsonObject();

    // Act Assert
    Assertions.assertThatThrownBy( // 验证构造TableSchema时抛出IllegalArgumentException
            () -> new TableSchema("ns.tb", invalidTableDefinition, Collections.emptyMap()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void
      buildTableMetadata_MissingColumnDefinitionInTableDefinition_ShouldThrowIllegalArgumentException() { // 测试方法：验证当表定义中缺少columns定义时，构造函数抛出IllegalArgumentException
    // Arrange
    String tableDefinitionJson = // 创建缺少columns定义的JSON字符串
        "{\"transaction\": false,"
            + "\"partition-key\": [\"c1\"],"
            + "\"clustering-key\": [\"c2 ASC\"]}";
    JsonObject invalidTableDefinition = // 解析JSON字符串为JsonObject
        JsonParser.parseString(tableDefinitionJson).getAsJsonObject();

    // Act Assert
    Assertions.assertThatThrownBy( // 验证构造TableSchema时抛出IllegalArgumentException
            () -> new TableSchema("ns.tb", invalidTableDefinition, Collections.emptyMap()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void
      buildTableMetadata_InvalidColumnTypeDefinitionInTableDefinition_ShouldThrowIllegalArgumentException() { // 测试方法：验证当表定义中包含无效的列类型时，构造函数抛出IllegalArgumentException
    // Arrange
    String tableDefinitionJson = // 创建包含无效列类型的JSON字符串
        "{\"transaction\": false,"
            + "\"partition-key\": [\"c1\"],"
            + "\"clustering-key\": [\"c2 ASC\"],"
            + "\"columns\": {\"c1\": \"INT\",\"c2\": \"TEXT\",\"c3\": \"INVALID_TYPE\"}}";
    JsonObject invalidTableDefinition = // 解析JSON字符串为JsonObject
        JsonParser.parseString(tableDefinitionJson).getAsJsonObject();

    // Act Assert
    Assertions.assertThatThrownBy( // 验证构造TableSchema时抛出IllegalArgumentException
            () -> new TableSchema("ns.tb", invalidTableDefinition, Collections.emptyMap()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void
      buildTableMetadata_ProperFormatTableDefinitionGiven_ShouldReturnProperTableMetadata() { // 测试方法：验证当提供格式正确的表定义时，能正确构建并返回TableMetadata对象
    String tableDefinitionJson = // 创建格式完整的表定义JSON字符串，包含所有支持的数据类型和配置
        "{\"transaction\": false,"
            + "\"partition-key\": [\"c1\"],"
            + "\"clustering-key\": [\"c3\",\"c4 ASC\",\"c6  DESC\"],"
            + "\"columns\": {"
            + "  \"c1\": \"INT\","
            + "  \"c2\": \"TEXT\","
            + "  \"c3\": \"BLOB\","
            + "  \"c4\": \"INT\","
            + "  \"c5\": \"BOOLEAN\","
            + "  \"c6\": \"FLOAT\","
            + "  \"c7\": \"DOUBLE\","
            + "  \"c8\": \"BIGINT\","
            + "  \"c9\": \"DATE\","
            + "  \"c10\": \"TIME\","
            + "  \"c11\": \"TIMESTAMP\","
            + "  \"c12\": \"TIMESTAMPTZ\""
            + "},"
            + "\"ru\": 5000,"
            + "\"compaction-strategy\": \"LCS\","
            + "\"secondary-index\": [\"c2\",\"c4\"]}";
    JsonObject tableDefinition = JsonParser.parseString(tableDefinitionJson).getAsJsonObject(); // 解析JSON字符串为JsonObject

    TableMetadata.Builder tableBuilder = TableMetadata.newBuilder(); // 创建TableMetadata构建器
    tableBuilder.addPartitionKey("c1"); // 添加分区键c1
    tableBuilder.addClusteringKey("c3"); // 添加聚集键c3，使用默认升序
    tableBuilder.addClusteringKey("c4"); // 添加聚集键c4，使用默认升序
    tableBuilder.addClusteringKey("c6", Order.DESC); // 添加聚集键c6，指定降序排序
    tableBuilder.addSecondaryIndex("c2"); // 添加二级索引c2
    tableBuilder.addSecondaryIndex("c4"); // 添加二级索引c4
    tableBuilder.addColumn("c1", DataType.INT); // 添加INT类型列c1
    tableBuilder.addColumn("c2", DataType.TEXT); // 添加TEXT类型列c2
    tableBuilder.addColumn("c3", DataType.BLOB); // 添加BLOB类型列c3
    tableBuilder.addColumn("c4", DataType.INT); // 添加INT类型列c4
    tableBuilder.addColumn("c5", DataType.BOOLEAN); // 添加BOOLEAN类型列c5
    tableBuilder.addColumn("c6", DataType.FLOAT); // 添加FLOAT类型列c6
    tableBuilder.addColumn("c7", DataType.DOUBLE); // 添加DOUBLE类型列c7
    tableBuilder.addColumn("c8", DataType.BIGINT); // 添加BIGINT类型列c8
    tableBuilder.addColumn("c9", DataType.DATE); // 添加DATE类型列c9
    tableBuilder.addColumn("c10", DataType.TIME); // 添加TIME类型列c10
    tableBuilder.addColumn("c11", DataType.TIMESTAMP); // 添加TIMESTAMP类型列c11
    tableBuilder.addColumn("c12", DataType.TIMESTAMPTZ); // 添加TIMESTAMPTZ类型列c12
    TableMetadata expectedTableMetadata = tableBuilder.build(); // 构建期望的TableMetadata对象

    // Act
    TableMetadata tableMetadata = // 创建TableSchema实例并获取构建的TableMetadata
        new TableSchema("ns.tb", tableDefinition, Collections.emptyMap()).getTableMetadata();

    // Assert
    Assertions.assertThat(tableMetadata).isEqualTo(expectedTableMetadata); // 验证实际构建的TableMetadata与期望的相等
  }

  @Test
  public void
      buildTableMetadata_ProperFormatTableDefinitionWithEncryptedColumnsGiven_ShouldReturnProperTableMetadata() { // 测试方法：验证当提供包含加密列的表定义时，能正确构建并返回带有加密标记的TableMetadata对象
    String tableDefinitionJson = // 创建包含加密列的表定义JSON字符串，列类型后带ENCRYPTED标记
        "{\"transaction\": false,"
            + "\"partition-key\": [\"c1\"],"
            + "\"clustering-key\": [\"c3\",\"c4 ASC\",\"c6  DESC\"],"
            + "\"columns\": {"
            + "  \"c1\": \"INT\","
            + "  \"c2\": \"TEXT ENCRYPTED\","
            + "  \"c3\": \"BLOB\","
            + "  \"c4\": \"INT\","
            + "  \"c5\": \"BOOLEAN  ENCRYPTED\","
            + "  \"c6\": \"INT\""
            + "}}";
    JsonObject tableDefinition = JsonParser.parseString(tableDefinitionJson).getAsJsonObject(); // 解析JSON字符串为JsonObject

    TableMetadata.Builder tableBuilder = TableMetadata.newBuilder(); // 创建TableMetadata构建器
    tableBuilder.addPartitionKey("c1"); // 添加分区键c1
    tableBuilder.addClusteringKey("c3"); // 添加聚集键c3，使用默认升序
    tableBuilder.addClusteringKey("c4"); // 添加聚集键c4，使用默认升序
    tableBuilder.addClusteringKey("c6", Order.DESC); // 添加聚集键c6，指定降序排序
    tableBuilder.addColumn("c1", DataType.INT); // 添加INT类型列c1，不加密
    tableBuilder.addColumn("c2", DataType.TEXT, true); // 添加TEXT类型列c2，设置为加密列
    tableBuilder.addColumn("c3", DataType.BLOB); // 添加BLOB类型列c3，不加密
    tableBuilder.addColumn("c4", DataType.INT); // 添加INT类型列c4，不加密
    tableBuilder.addColumn("c5", DataType.BOOLEAN, true); // 添加BOOLEAN类型列c5，设置为加密列
    tableBuilder.addColumn("c6", DataType.INT); // 添加INT类型列c6，不加密
    TableMetadata expectedTableMetadata = tableBuilder.build(); // 构建期望的TableMetadata对象

    // Act
    TableMetadata tableMetadata = // 创建TableSchema实例并获取构建的TableMetadata
        new TableSchema("ns.tb", tableDefinition, Collections.emptyMap()).getTableMetadata();

    // Assert
    Assertions.assertThat(tableMetadata).isEqualTo(expectedTableMetadata); // 验证实际构建的TableMetadata与期望的相等
  }

  @Test
  public void Table_WrongFormatTableFullNameGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证当提供格式错误的表全名（缺少点分隔符）时，构造函数抛出IllegalArgumentException
    // Arrange
    String tableFullName = "namespace_and_table_without_dot_separator"; // 创建缺少点分隔符的表全名

    // Act Assert
    Assertions.assertThatThrownBy( // 验证构造TableSchema时抛出IllegalArgumentException
            () -> new TableSchema(tableFullName, tableDefinition, Collections.emptyMap()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void
      constructor_TableDefinitionWithoutTransactionGiven_ShouldConstructProperTableSchema() { // 测试方法：验证当提供不包含transaction字段的表定义时，能正确构造TableSchema并返回正确的TableMetadata
    String tableDefinitionJson = // 创建不包含transaction字段的表定义JSON字符串
        "{\"partition-key\": [\"c1\"],"
            + "\"clustering-key\": [\"c3\",\"c4 ASC\",\"c6  DESC\"],"
            + "\"columns\": {"
            + "  \"c1\": \"INT\","
            + "  \"c2\": \"TEXT\","
            + "  \"c3\": \"BLOB\","
            + "  \"c4\": \"INT\","
            + "  \"c5\": \"BOOLEAN\","
            + "  \"c6\": \"INT\""
            + "},"
            + "\"secondary-index\": [\"c2\",\"c4\"]}";
    JsonObject tableDefinition = JsonParser.parseString(tableDefinitionJson).getAsJsonObject(); // 解析JSON字符串为JsonObject

    TableMetadata.Builder tableBuilder = TableMetadata.newBuilder(); // 创建TableMetadata构建器
    tableBuilder.addPartitionKey("c1"); // 添加分区键c1
    tableBuilder.addClusteringKey("c3"); // 添加聚集键c3，使用默认升序
    tableBuilder.addClusteringKey("c4"); // 添加聚集键c4，使用默认升序
    tableBuilder.addClusteringKey("c6", Order.DESC); // 添加聚集键c6，指定降序排序
    tableBuilder.addSecondaryIndex("c2"); // 添加二级索引c2
    tableBuilder.addSecondaryIndex("c4"); // 添加二级索引c4
    tableBuilder.addColumn("c1", DataType.INT); // 添加INT类型列c1
    tableBuilder.addColumn("c2", DataType.TEXT); // 添加TEXT类型列c2
    tableBuilder.addColumn("c3", DataType.BLOB); // 添加BLOB类型列c3
    tableBuilder.addColumn("c4", DataType.INT); // 添加INT类型列c4
    tableBuilder.addColumn("c5", DataType.BOOLEAN); // 添加BOOLEAN类型列c5
    tableBuilder.addColumn("c6", DataType.INT); // 添加INT类型列c6
    TableMetadata expectedTableMetadata = tableBuilder.build(); // 构建期望的TableMetadata对象

    // Act
    TableSchema tableSchema = new TableSchema("ns.tb", tableDefinition, Collections.emptyMap()); // 创建TableSchema实例

    // Assert
    Assertions.assertThat(tableSchema.getTableMetadata()).isEqualTo(expectedTableMetadata); // 验证TableSchema的TableMetadata与期望的相等
    Assertions.assertThat(tableSchema.isTransactionTable()).isTrue(); // 验证TableSchema被正确识别为事务表
  }
}