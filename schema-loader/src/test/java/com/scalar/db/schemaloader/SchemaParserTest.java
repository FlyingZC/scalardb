package com.scalar.db.schemaloader;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.DataType;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

public class SchemaParserTest { // SchemaParser的单元测试类,用于验证Schema解析器能否正确解析序列化的Schema JSON字符串并转换为TableSchema对象列表

  @Test
  public void parse_ProperSerializedSchemaJsonAndOptionsGiven_ShouldParseCorrectly() // 测试方法:当提供正确的序列化Schema JSON和选项时,解析器应该能够正确解析出所有表结构信息
      throws SchemaLoaderException {
    // Arrange // 准备测试数据阶段
    String serializedSchemaJson = // 定义包含三个表定义的JSON字符串,模拟真实的Schema配置
        "{"
            + "  \"sample_db.sample_table\": {" // 第一个表:sample_db.sample_table,非事务表
            + "    \"transaction\": false," // 标记为非事务表
            + "    \"partition-key\": [" // 定义分区键
            + "      \"c1\"," // 分区键字段1
            + "      \"c2\"" // 分区键字段2
            + "    ],"
            + "    \"clustering-key\": [" // 定义聚类键
            + "      \"c3 ASC\"," // 聚类键字段1,升序排列
            + "      \"c4 DESC\"" // 聚类键字段2,降序排列
            + "    ],"
            + "    \"columns\": {" // 定义所有列及其数据类型
            + "      \"c1\": \"INT\"," // c1列:整数类型
            + "      \"c2\": \"TEXT\"," // c2列:文本类型
            + "      \"c3\": \"BLOB\"," // c3列:二进制大对象类型
            + "      \"c4\": \"FLOAT\"," // c4列:浮点类型
            + "      \"c5\": \"BOOLEAN\"," // c5列:布尔类型
            + "      \"c6\": \"DOUBLE\"," // c6列:双精度浮点类型
            + "      \"c7\": \"BIGINT\"" // c7列:长整型
            + "    },"
            + "    \"secondary-index\": [" // 定义二级索引
            + "      \"c5\"," // 在c5列上创建二级索引
            + "      \"c6\"" // 在c6列上创建二级索引
            + "    ],"
            + "    \"ru\": 5000," // 设置读写单元数为5000(Cassandra特有配置)
            + "    \"compaction-strategy\": \"LCS\"" // 设置压缩策略为LCS(Cassandra特有配置)
            + "  },"
            + "  \"sample_db.sample_table1\": {" // 第二个表:sample_db.sample_table1,事务表
            + "    \"transaction\": true," // 标记为事务表
            + "    \"partition-key\": [" // 定义分区键
            + "      \"c1\"" // 分区键字段1
            + "    ],"
            + "    \"clustering-key\": [" // 定义聚类键
            + "      \"c4\"" // 聚类键字段1
            + "    ],"
            + "    \"columns\": {" // 定义所有列及其数据类型
            + "      \"c1\": \"INT\"," // c1列:整数类型
            + "      \"c2\": \"TEXT\"," // c2列:文本类型
            + "      \"c3\": \"INT\"," // c3列:整数类型
            + "      \"c4\": \"INT\"," // c4列:整数类型
            + "      \"c5\": \"BOOLEAN\"" // c5列:布尔类型
            + "    }"
            + "  },"
            + "  \"sample_db2.sample_table2\": {" // 第三个表:sample_db2.sample_table2,非事务表
            + "    \"transaction\": false," // 标记为非事务表
            + "    \"partition-key\": [" // 定义分区键
            + "      \"c1\"" // 分区键字段1
            + "    ],"
            + "    \"clustering-key\": [" // 定义聚类键
            + "      \"c4\"," // 聚类键字段1
            + "      \"c3\"" // 聚类键字段2
            + "    ],"
            + "    \"columns\": {" // 定义所有列及其数据类型
            + "      \"c1\": \"INT\"," // c1列:整数类型
            + "      \"c2\": \"TEXT\"," // c2列:文本类型
            + "      \"c3\": \"INT\"," // c3列:整数类型
            + "      \"c4\": \"INT\"," // c4列:整数类型
            + "      \"c5\": \"BOOLEAN\"" // c5列:布尔类型
            + "    }"
            + "  }"
            + "}";
    Map<String, String> option = Collections.emptyMap(); // 创建空的选项映射,表示没有额外的配置选项
    SchemaParser parser = new SchemaParser(serializedSchemaJson, option); // 创建SchemaParser实例,传入JSON字符串和选项映射

    // Act // 执行测试操作阶段
    List<TableSchema> actual = parser.parse(); // 调用parser的parse方法,将JSON解析为TableSchema对象列表

    // Assert // 验证测试结果阶段
    assertThat(actual.size()).isEqualTo(3); // 验证解析出的表数量是否为3个

    assertThat(actual.get(0).getNamespace()).isEqualTo("sample_db"); // 验证第一个表的命名空间是否为sample_db
    assertThat(actual.get(0).getTable()).isEqualTo("sample_table"); // 验证第一个表的表名是否为sample_table
    assertThat(actual.get(0).isTransactionTable()).isFalse(); // 验证第一个表是否为非事务表
    assertThat(actual.get(0).getOptions()) // 验证第一个表的选项配置
        .isEqualTo(ImmutableMap.of("ru", "5000", "compaction-strategy", "LCS")); // 期望包含ru和compaction-strategy两个选项
    TableMetadata tableMetadata = actual.get(0).getTableMetadata(); // 获取第一个表的表元数据对象
    assertThat(tableMetadata.getPartitionKeyNames()) // 验证分区键名称集合
        .isEqualTo(new LinkedHashSet<>(Arrays.asList("c1", "c2"))); // 期望包含c1和c2两个字段,保持顺序
    assertThat(tableMetadata.getClusteringKeyNames()) // 验证聚类键名称集合
        .isEqualTo(new LinkedHashSet<>(Arrays.asList("c3", "c4"))); // 期望包含c3和c4两个字段,保持顺序
    assertThat(tableMetadata.getClusteringOrder("c3")).isEqualTo(Order.ASC); // 验证c3字段的排序方式是否为升序
    assertThat(tableMetadata.getClusteringOrder("c4")).isEqualTo(Order.DESC); // 验证c4字段的排序方式是否为降序
    assertThat(tableMetadata.getColumnNames()) // 验证所有列名集合
        .isEqualTo(new LinkedHashSet<>(Arrays.asList("c1", "c2", "c3", "c4", "c5", "c6", "c7"))); // 期望包含所有7个字段,保持顺序
    assertThat(tableMetadata.getColumnDataType("c1")).isEqualTo(DataType.INT); // 验证c1列的数据类型是否为INT
    assertThat(tableMetadata.getColumnDataType("c2")).isEqualTo(DataType.TEXT); // 验证c2列的数据类型是否为TEXT
    assertThat(tableMetadata.getColumnDataType("c3")).isEqualTo(DataType.BLOB); // 验证c3列的数据类型是否为BLOB
    assertThat(tableMetadata.getColumnDataType("c4")).isEqualTo(DataType.FLOAT); // 验证c4列的数据类型是否为FLOAT
    assertThat(tableMetadata.getColumnDataType("c5")).isEqualTo(DataType.BOOLEAN); // 验证c5列的数据类型是否为BOOLEAN
    assertThat(tableMetadata.getColumnDataType("c6")).isEqualTo(DataType.DOUBLE); // 验证c6列的数据类型是否为DOUBLE
    assertThat(tableMetadata.getColumnDataType("c7")).isEqualTo(DataType.BIGINT); // 验证c7列的数据类型是否为BIGINT
    assertThat(tableMetadata.getSecondaryIndexNames()) // 验证二级索引名称集合
        .isEqualTo(new HashSet<>(Arrays.asList("c5", "c6"))); // 期望包含c5和c6两个字段的索引

    assertThat(actual.get(1).getNamespace()).isEqualTo("sample_db"); // 验证第二个表的命名空间是否为sample_db
    assertThat(actual.get(1).getTable()).isEqualTo("sample_table1"); // 验证第二个表的表名是否为sample_table1
    assertThat(actual.get(1).isTransactionTable()).isTrue(); // 验证第二个表是否为事务表
    assertThat(actual.get(1).getOptions()).isEmpty(); // 验证第二个表的选项配置是否为空
    tableMetadata = actual.get(1).getTableMetadata(); // 获取第二个表的表元数据对象
    assertThat(tableMetadata.getPartitionKeyNames()) // 验证分区键名称集合
        .isEqualTo(new LinkedHashSet<>(Collections.singletonList("c1"))); // 期望只包含c1一个字段
    assertThat(tableMetadata.getClusteringKeyNames()) // 验证聚类键名称集合
        .isEqualTo(new LinkedHashSet<>(Collections.singletonList("c4"))); // 期望只包含c4一个字段
    assertThat(tableMetadata.getClusteringOrder("c4")).isEqualTo(Order.ASC); // 验证c4字段的排序方式是否为升序(默认)
    assertThat(tableMetadata.getColumnNames()) // 验证所有列名集合
        .isEqualTo(new LinkedHashSet<>(Arrays.asList("c1", "c2", "c3", "c4", "c5"))); // 期望包含5个字段,保持顺序
    assertThat(tableMetadata.getColumnDataType("c1")).isEqualTo(DataType.INT); // 验证c1列的数据类型是否为INT
    assertThat(tableMetadata.getColumnDataType("c2")).isEqualTo(DataType.TEXT); // 验证c2列的数据类型是否为TEXT
    assertThat(tableMetadata.getColumnDataType("c3")).isEqualTo(DataType.INT); // 验证c3列的数据类型是否为INT
    assertThat(tableMetadata.getColumnDataType("c4")).isEqualTo(DataType.INT); // 验证c4列的数据类型是否为INT
    assertThat(tableMetadata.getColumnDataType("c5")).isEqualTo(DataType.BOOLEAN); // 验证c5列的数据类型是否为BOOLEAN
    assertThat(tableMetadata.getSecondaryIndexNames()).isEmpty(); // 验证二级索引名称集合是否为空

    assertThat(actual.get(2).getNamespace()).isEqualTo("sample_db2"); // 验证第三个表的命名空间是否为sample_db2
    assertThat(actual.get(2).getTable()).isEqualTo("sample_table2"); // 验证第三个表的表名是否为sample_table2
    assertThat(actual.get(2).isTransactionTable()).isFalse(); // 验证第三个表是否为非事务表
    assertThat(actual.get(2).getOptions()).isEmpty(); // 验证第三个表的选项配置是否为空
    tableMetadata = actual.get(2).getTableMetadata(); // 获取第三个表的表元数据对象
    assertThat(tableMetadata.getPartitionKeyNames()) // 验证分区键名称集合
        .isEqualTo(new LinkedHashSet<>(Collections.singletonList("c1"))); // 期望只包含c1一个字段
    assertThat(tableMetadata.getClusteringKeyNames()) // 验证聚类键名称集合
        .isEqualTo(new LinkedHashSet<>(Arrays.asList("c4", "c3"))); // 期望包含c4和c3两个字段,注意顺序与JSON中定义的顺序一致
    assertThat(tableMetadata.getClusteringOrder("c4")).isEqualTo(Order.ASC); // 验证c4字段的排序方式是否为升序(默认)
    assertThat(tableMetadata.getClusteringOrder("c3")).isEqualTo(Order.ASC); // 验证c3字段的排序方式是否为升序(默认)
    assertThat(tableMetadata.getColumnNames()) // 验证所有列名集合
        .isEqualTo(new LinkedHashSet<>(Arrays.asList("c1", "c2", "c3", "c4", "c5"))); // 期望包含5个字段,保持顺序
    assertThat(tableMetadata.getColumnDataType("c1")).isEqualTo(DataType.INT); // 验证c1列的数据类型是否为INT
    assertThat(tableMetadata.getColumnDataType("c2")).isEqualTo(DataType.TEXT); // 验证c2列的数据类型是否为TEXT
    assertThat(tableMetadata.getColumnDataType("c3")).isEqualTo(DataType.INT); // 验证c3列的数据类型是否为INT
    assertThat(tableMetadata.getColumnDataType("c4")).isEqualTo(DataType.INT); // 验证c4列的数据类型是否为INT
    assertThat(tableMetadata.getColumnDataType("c5")).isEqualTo(DataType.BOOLEAN); // 验证c5列的数据类型是否为BOOLEAN
    assertThat(tableMetadata.getSecondaryIndexNames()).isEmpty(); // 验证二级索引名称集合是否为空
  }
}
