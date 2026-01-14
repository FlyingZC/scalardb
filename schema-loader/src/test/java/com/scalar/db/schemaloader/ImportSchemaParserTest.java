package com.scalar.db.schemaloader; // 声明包名，表示该类属于schema-loader模块中的schemaloader子包

import static org.assertj.core.api.Assertions.assertThat; // 静态导入AssertJ的断言方法，用于编写可读性强的测试断言
import static org.assertj.core.api.Assertions.entry; // 静态导入AssertJ的entry方法，用于创建Map条目对象

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map类，用于创建线程安全的不可变映射
import java.util.List; // 导入Java集合框架的List接口，用于存储有序的元素集合
import java.util.Map; // 导入Java集合框架的Map接口，用于存储键值对映射
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，用于标记测试方法

public class ImportSchemaParserTest { // ImportSchemaParser测试类，用于测试ImportSchemaParser的JSON解析功能，验证其能否正确解析序列化的schema JSON字符串并应用全局选项

  @Test // JUnit测试注解，标记该方法为测试方法，JUnit引擎会自动执行
  public void parse_ProperSerializedSchemaJsonAndOptionsGiven_ShouldParseCorrectly() // 测试方法：验证当提供正确的序列化schema JSON和全局选项时，ImportSchemaParser能否正确解析并生成ImportTableSchema对象列表
      throws SchemaLoaderException { // 方法声明抛出SchemaLoaderException，表示解析过程中可能发生的schema加载异常
    // Arrange // 测试准备阶段：设置测试所需的输入数据和对象
    Map<String, String> globalOptions = ImmutableMap.of("ru", "4000", "replication-factor", "1"); // 创建全局选项不可变Map，包含读一致性级别ru=4000和复制因子replication-factor=1，这些选项将应用到所有表
    String serializedSchemaJson = // 定义序列化的schema JSON字符串，包含三个表的配置信息
        "{" // JSON对象开始
            + "  \"sample_db.sample_table1\": {" // 第一个表：sample_db命名空间下的sample_table1表
            + "    \"transaction\": true" // 配置为事务表，表示该表支持分布式事务
            + "  }," // 第一个表配置结束
            + "  \"sample_db.sample_table2\": {" // 第二个表：sample_db命名空间下的sample_table2表
            + "    \"transaction\": false" // 配置为非事务表，表示该表仅支持基本CRUD操作
            + "  }," // 第二个表配置结束
            + "  \"sample_db.sample_table3\": {" // 第三个表：sample_db命名空间下的sample_table3表，包含完整的schema定义
            + "    \"partition-key\": [" // 分区键配置，定义表的分区策略
            + "      \"c1\"," // 第一个分区键列名c1
            + "      \"c2\"" // 第二个分区键列名c2，组合分区键
            + "    ]," // 分区键数组结束
            + "    \"clustering-key\": [" // 聚集键配置，定义数据在分区内的排序方式
            + "      \"c3 ASC\"," // 第一个聚集键c3，按升序排列
            + "      \"c4 DESC\"" // 第二个聚集键c4，按降序排列
            + "    ]," // 聚集键数组结束
            + "    \"columns\": {" // 列定义，指定表中所有列的数据类型
            + "      \"c1\": \"INT\"," // 列c1的数据类型为整型
            + "      \"c2\": \"TEXT\"," // 列c2的数据类型为文本型
            + "      \"c3\": \"BLOB\"," // 列c3的数据类型为二进制大对象
            + "      \"c4\": \"FLOAT\"," // 列c4的数据类型为浮点型
            + "      \"c5\": \"BOOLEAN\"," // 列c5的数据类型为布尔型
            + "      \"c6\": \"DOUBLE\"," // 列c6的数据类型为双精度浮点型
            + "      \"c7\": \"BIGINT\"" // 列c7的数据类型为长整型
            + "    }," // 列定义结束
            + "    \"secondary-index\": [" // 二级索引配置，用于创建额外的查询索引
            + "      \"c5\"," // 在列c5上创建二级索引
            + "      \"c6\"" // 在列c6上创建二级索引
            + "    ]," // 二级索引数组结束
            + "    \"ru\": 5000," // 表级别的读一致性级别ru=5000，会覆盖全局选项
            + "    \"compaction-strategy\": \"LCS\"" // 压缩策略配置为LCS（Leveled Compaction Strategy），这是Cassandra特有的存储优化策略
            + "  }" // 第三个表配置结束
            + "}"; // JSON对象结束
    ImportSchemaParser parser = new ImportSchemaParser(serializedSchemaJson, globalOptions); // 创建ImportSchemaParser实例，传入序列化JSON字符串和全局选项，准备进行解析

    // Act // 测试执行阶段：调用被测试的方法
    List<ImportTableSchema> actual = parser.parse(); // 调用parser的parse方法，解析JSON字符串并返回ImportTableSchema对象列表

    // Assert // 测试断言阶段：验证结果是否符合预期
    assertThat(actual.size()).isEqualTo(3); // 断言解析结果包含3个表配置对象

    assertThat(actual.get(0).getNamespace()).isEqualTo("sample_db"); // 断言第一个表的命名空间为sample_db
    assertThat(actual.get(0).getTable()).isEqualTo("sample_table1"); // 断言第一个表的表名为sample_table1
    assertThat(actual.get(0).isTransactionTable()).isTrue(); // 断言第一个表是事务表
    assertThat(actual.get(0).getOptions()) // 断言第一个表的选项配置
        .containsOnly(entry("ru", "4000"), entry("replication-factor", "1")); // 验证选项仅包含全局的ru=4000和replication-factor=1，因为表级别没有覆盖这些选项

    assertThat(actual.get(1).getNamespace()).isEqualTo("sample_db"); // 断言第二个表的命名空间为sample_db
    assertThat(actual.get(1).getTable()).isEqualTo("sample_table2"); // 断言第二个表的表名为sample_table2
    assertThat(actual.get(1).isTransactionTable()).isFalse(); // 断言第二个表是非事务表
    assertThat(actual.get(1).getOptions()) // 断言第二个表的选项配置
        .containsOnly(entry("ru", "4000"), entry("replication-factor", "1")); // 验证选项仅包含全局的ru=4000和replication-factor=1

    assertThat(actual.get(2).getNamespace()).isEqualTo("sample_db"); // 断言第三个表的命名空间为sample_db
    assertThat(actual.get(2).getTable()).isEqualTo("sample_table3"); // 断言第三个表的表名为sample_table3
    assertThat(actual.get(2).isTransactionTable()).isTrue(); // 断言第三个表是事务表（默认值，因为JSON中未明确指定transaction字段）
    assertThat(actual.get(2).getOptions()) // 断言第三个表的选项配置
        .containsOnly( // 验证选项包含表级别的ru=5000、compaction-strategy=LCS，以及全局的replication-factor=1
            entry("ru", "5000"), // 表级别的ru选项覆盖了全局的4000
            entry("compaction-strategy", "LCS"), // 表级别的压缩策略
            entry("replication-factor", "1")); // 全局的复制因子选项
  }
} // 类定义结束
