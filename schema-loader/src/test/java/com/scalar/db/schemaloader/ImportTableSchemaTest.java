package com.scalar.db.schemaloader; // 定义测试类所在的包路径，属于schema-loader模块的测试包

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于断言测试结果
import static org.assertj.core.api.Assertions.entry; // 导入AssertJ的entry静态方法，用于创建Map条目对象

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map类，用于创建不可修改的Map对象
import com.google.gson.JsonObject; // 导入Gson库的JsonObject类，用于处理JSON对象数据
import com.google.gson.JsonParser; // 导入Gson库的JsonParser类，用于解析JSON字符串为JsonObject
import com.scalar.db.io.DataType; // 导入ScalarDB的DataType枚举类，定义数据库支持的数据类型
import java.util.Collections; // 导入Java集合工具类，用于创建空集合等操作
import org.assertj.core.api.Assertions; // 导入AssertJ的Assertions类，提供断言和异常验证功能
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito的MockitoAnnotations类，用于初始化Mock对象

public class ImportTableSchemaTest { // 定义ImportTableSchema类的单元测试类，测试导入表Schema的功能

  @Mock private JsonObject tableDefinition; // 使用Mockito创建JsonObject的模拟对象，用于测试表定义的JSON对象

  @BeforeEach // JUnit5注解，标记在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 测试前的初始化方法，抛出异常以处理可能的初始化错误
    MockitoAnnotations.openMocks(this).close(); // 初始化当前类中所有使用@Mock注解的模拟对象，并立即关闭Mock对象创建器
  } // setUp方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void constructor_DefinitionWithTransactionTrueGiven_ShouldConstructProperTableSchema() { // 测试方法：验证当表定义中transaction为true时，能正确构造ImportTableSchema对象
    String tableDefinitionJson = "{\"transaction\": true}"; // 创建包含transaction字段为true的JSON字符串，模拟事务表的定义
    JsonObject tableDefinition = JsonParser.parseString(tableDefinitionJson).getAsJsonObject(); // 使用JsonParser将JSON字符串解析为JsonObject对象

    // Act // 标注测试的执行阶段，下面是实际要测试的代码
    ImportTableSchema tableSchema = // 创建ImportTableSchema实例，传入表全名、表定义JSON对象和空的选项Map
        new ImportTableSchema("ns.tbl", tableDefinition, Collections.emptyMap()); // 使用命名空间"ns"和表名"tbl"创建表Schema对象

    // Assert // 标注测试的断言阶段，下面是验证测试结果的断言代码
    assertThat(tableSchema.getNamespace()).isEqualTo("ns"); // 断言：验证表Schema的命名空间为"ns"
    assertThat(tableSchema.getTable()).isEqualTo("tbl"); // 断言：验证表Schema的表名为"tbl"
    assertThat(tableSchema.isTransactionTable()).isEqualTo(true); // 断言：验证该表是事务表（transaction属性为true）
    assertThat(tableSchema.getOptions()).isEmpty(); // 断言：验证表Schema的选项Map为空
    assertThat(tableSchema.getOverrideColumnsType()).isEmpty(); // 断言：验证表Schema的列类型覆盖Map为空
  } // 测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void constructor_DefinitionWithTransactionFalseGiven_ShouldConstructProperTableSchema() { // 测试方法：验证当表定义中transaction为false时，能正确构造ImportTableSchema对象
    String tableDefinitionJson = "{\"transaction\": false}"; // 创建包含transaction字段为false的JSON字符串，模拟非事务表的定义
    JsonObject tableDefinition = JsonParser.parseString(tableDefinitionJson).getAsJsonObject(); // 使用JsonParser将JSON字符串解析为JsonObject对象

    // Act // 标注测试的执行阶段，下面是实际要测试的代码
    ImportTableSchema tableSchema = // 创建ImportTableSchema实例，传入表全名、表定义JSON对象和空的选项Map
        new ImportTableSchema("ns.tbl", tableDefinition, Collections.emptyMap()); // 使用命名空间"ns"和表名"tbl"创建表Schema对象

    // Assert // 标注测试的断言阶段，下面是验证测试结果的断言代码
    assertThat(tableSchema.getNamespace()).isEqualTo("ns"); // 断言：验证表Schema的命名空间为"ns"
    assertThat(tableSchema.getTable()).isEqualTo("tbl"); // 断言：验证表Schema的表名为"tbl"
    assertThat(tableSchema.isTransactionTable()).isEqualTo(false); // 断言：验证该表不是事务表（transaction属性为false）
    assertThat(tableSchema.getOptions()).isEmpty(); // 断言：验证表Schema的选项Map为空
    assertThat(tableSchema.getOverrideColumnsType()).isEmpty(); // 断言：验证表Schema的列类型覆盖Map为空
  } // 测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void // 测试方法开始，验证当表定义中包含override-columns-type字段时，能正确构造ImportTableSchema对象
      constructor_DefinitionWithOverrideColumnsTypeGiven_ShouldConstructProperTableSchema() { // 测试方法名称：验证列类型覆盖功能
    String tableDefinitionJson = // 创建包含override-columns-type字段的JSON字符串，定义列类型覆盖映射
        "{" // JSON字符串开始
            + "    \"transaction\": true," // 设置transaction为true，表示这是一个事务表
            + "    \"override-columns-type\": {" // 定义override-columns-type对象，用于覆盖列的数据类型
            + "      \"c3\": \"TIME\"," // 将列"c3"的类型覆盖为TIME类型
            + "      \"c5\": \"TIMESTAMP\"" // 将列"c5"的类型覆盖为TIMESTAMP类型
            + "    }" // override-columns-type对象结束
            + "  }"; // JSON字符串结束
    JsonObject tableDefinition = JsonParser.parseString(tableDefinitionJson).getAsJsonObject(); // 使用JsonParser将JSON字符串解析为JsonObject对象

    // Act // 标注测试的执行阶段，下面是实际要测试的代码
    ImportTableSchema tableSchema = // 创建ImportTableSchema实例，传入表全名、表定义JSON对象和空的选项Map
        new ImportTableSchema("ns.tbl", tableDefinition, Collections.emptyMap()); // 使用命名空间"ns"和表名"tbl"创建表Schema对象

    // Assert // 标注测试的断言阶段，下面是验证测试结果的断言代码
    assertThat(tableSchema.getNamespace()).isEqualTo("ns"); // 断言：验证表Schema的命名空间为"ns"
    assertThat(tableSchema.getTable()).isEqualTo("tbl"); // 断言：验证表Schema的表名为"tbl"
    assertThat(tableSchema.isTransactionTable()).isEqualTo(true); // 断言：验证该表是事务表（transaction属性为true）
    assertThat(tableSchema.getOptions()).isEmpty(); // 断言：验证表Schema的选项Map为空
    assertThat(tableSchema.getOverrideColumnsType()) // 断言：验证表Schema的列类型覆盖Map包含正确的条目
        .containsOnly(entry("c3", DataType.TIME), entry("c5", DataType.TIMESTAMP)); // 验证覆盖映射中包含c3->TIME和c5->TIMESTAMP两个条目
  } // 测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void constructor_WrongFormatTableFullNameGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证当表全名格式错误时，构造函数应抛出IllegalArgumentException异常
    // Arrange // 标注测试的准备阶段，下面是测试数据的准备代码
    String tableFullName = "namespace_and_table_without_dot_separator"; // 创建格式错误的表全名字符串，缺少命名空间和表名之间的点分隔符

    // Act Assert // 标注测试的执行和断言阶段，验证执行时抛出预期的异常
    Assertions.assertThatThrownBy( // 使用AssertJ验证执行lambda表达式时会抛出异常
            () -> new ImportTableSchema(tableFullName, tableDefinition, Collections.emptyMap())) // lambda表达式：尝试使用错误的表全名创建ImportTableSchema对象
        .isInstanceOf(IllegalArgumentException.class); // 断言：验证抛出的异常类型为IllegalArgumentException
  } // 测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void constructor_DefinitionWithoutTransactionGiven_ShouldConstructProperTableSchema() { // 测试方法：验证当表定义中不包含transaction字段时，能正确构造ImportTableSchema对象（默认为事务表）
    String tableDefinitionJson = "{}"; // 创建空的JSON字符串，模拟不包含transaction字段的表定义
    JsonObject tableDefinition = JsonParser.parseString(tableDefinitionJson).getAsJsonObject(); // 使用JsonParser将JSON字符串解析为JsonObject对象

    // Act // 标注测试的执行阶段，下面是实际要测试的代码
    ImportTableSchema tableSchema = // 创建ImportTableSchema实例，传入表全名、表定义JSON对象和空的选项Map
        new ImportTableSchema("ns.tbl", tableDefinition, Collections.emptyMap()); // 使用命名空间"ns"和表名"tbl"创建表Schema对象

    // Assert // 标注测试的断言阶段，下面是验证测试结果的断言代码
    assertThat(tableSchema.getNamespace()).isEqualTo("ns"); // 断言：验证表Schema的命名空间为"ns"
    assertThat(tableSchema.getTable()).isEqualTo("tbl"); // 断言：验证表Schema的表名为"tbl"
    assertThat(tableSchema.isTransactionTable()).isEqualTo(true); // 断言：验证该表默认是事务表（当未指定transaction时默认为true）
    assertThat(tableSchema.getOptions()).isEmpty(); // 断言：验证表Schema的选项Map为空
    assertThat(tableSchema.getOverrideColumnsType()).isEmpty(); // 断言：验证表Schema的列类型覆盖Map为空
  } // 测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void constructor_DefinitionWithGlobalAndSchemaOptions_ShouldConstructWithProperOptions() { // 测试方法：验证当同时提供全局选项和Schema选项时，能正确合并选项
    String tableDefinitionJson = // 创建包含多种字段的JSON字符串，模拟复杂的表定义
        "{\"partition-key\": \"ignored\", \"columns\": \"ignored\", \"clustering-key\": \"ignored\", \"secondary-index\": \"ignored\",\"transaction\": false, \"opt1\": \"schema-opt1\", \"opt3\": \"schema-opt3\", \"override-columns-type\": {\"c1\": \"DOUBLE\"}}"; // JSON字符串包含partition-key、columns、clustering-key、secondary-index（这些字段在ImportTableSchema中会被忽略）、transaction为false、schema级别的opt1和opt3选项、以及override-columns-type定义
    JsonObject tableDefinition = JsonParser.parseString(tableDefinitionJson).getAsJsonObject(); // 使用JsonParser将JSON字符串解析为JsonObject对象

    // Act // 标注测试的执行阶段，下面是实际要测试的代码
    ImportTableSchema tableSchema = // 创建ImportTableSchema实例，传入表全名、表定义JSON对象和全局选项Map
        new ImportTableSchema( // 构造函数调用
            "ns.tbl", // 表全名，包含命名空间"ns"和表名"tbl"
            tableDefinition, // 表定义的JsonObject对象
            ImmutableMap.of("opt1", "global-opt1", "opt2", "global-opt2")); // 全局选项Map，包含opt1和opt2两个选项

    // Assert // 标注测试的断言阶段，下面是验证测试结果的断言代码
    assertThat(tableSchema.getNamespace()).isEqualTo("ns"); // 断言：验证表Schema的命名空间为"ns"
    assertThat(tableSchema.getTable()).isEqualTo("tbl"); // 断言：验证表Schema的表名为"tbl"
    assertThat(tableSchema.isTransactionTable()).isEqualTo(false); // 断言：验证该表不是事务表（transaction属性为false）
    assertThat(tableSchema.getOptions()) // 断言：验证表Schema的选项Map包含正确的合并结果
        .containsOnly( // 验证选项Map只包含以下三个条目
            entry("opt1", "schema-opt1"), // opt1的值被schema级别的选项覆盖（schema-opt1优先于global-opt1）
            entry("opt2", "global-opt2"), // opt2的值来自全局选项（schema中未定义，使用全局值）
            entry("opt3", "schema-opt3")); // opt3的值来自schema级别选项
    assertThat(tableSchema.getOverrideColumnsType()).containsOnly(entry("c1", DataType.DOUBLE)); // 断言：验证列类型覆盖Map包含c1->DOUBLE条目
  } // 测试方法结束
} // 测试类结束