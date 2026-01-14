package com.scalar.db.storage.cassandra; // cassandra存储适配器包，包含Cassandra相关的所有实现类和测试类

import static org.assertj.core.api.Assertions.assertThatThrownBy; // 静态导入AssertJ断言库的方法，用于验证异常情况
import static org.mockito.ArgumentMatchers.any; // 静态导入Mockito的any匹配器，用于匹配任意参数
import static org.mockito.ArgumentMatchers.anyInt; // 静态导入Mockito的anyInt匹配器，用于匹配任意整数参数
import static org.mockito.ArgumentMatchers.anyString; // 静态导入Mockito的anyString匹配器，用于匹配任意字符串参数
import static org.mockito.Mockito.verify; // 静态导入Mockito的verify方法，用于验证mock对象的调用
import static org.mockito.Mockito.when; // 静态导入Mockito的when方法，用于设置mock对象的行为

import com.datastax.driver.core.BoundStatement; // 导入Cassandra驱动中的BoundStatement类，表示已绑定的预编译语句
import com.datastax.driver.core.ConsistencyLevel; // 导入Cassandra驱动中的ConsistencyLevel枚举，定义一致性级别
import com.datastax.driver.core.PreparedStatement; // 导入Cassandra驱动中的PreparedStatement类，表示预编译语句
import com.datastax.driver.core.Session; // 导入Cassandra驱动中的Session类，表示与Cassandra集群的会话
import com.google.common.base.Joiner; // 导入Google Guava库的Joiner工具类，用于字符串连接
import com.scalar.db.api.ConditionBuilder; // 导入ScalarDB API的条件构建器，用于构建条件表达式
import com.scalar.db.api.Consistency; // 导入ScalarDB API的一致性枚举，定义数据库操作的一致性级别
import com.scalar.db.api.Put; // 导入ScalarDB API的Put操作类，表示插入或更新操作
import com.scalar.db.api.PutIf; // 导入ScalarDB API的PutIf条件类，表示基于条件的Put操作
import com.scalar.db.api.PutIfExists; // 导入ScalarDB API的PutIfExists条件类，表示仅当记录存在时执行Put操作
import com.scalar.db.io.Key; // 导入ScalarDB IO模块的Key类，表示数据库记录的主键（分区键或聚类键）
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建模拟对象
import org.mockito.Mockito; // 导入Mockito主类，提供静态方法用于mock对象的创建和操作
import org.mockito.MockitoAnnotations; // 导入Mockito的MockitoAnnotations类，用于初始化Mock注解

public class UpdateStatementHandlerTest { // UpdateStatementHandler的单元测试类，专门测试Cassandra的UPDATE语句处理器
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 测试用的命名空间常量，用于模拟数据库命名空间
  private static final String ANY_TABLE_NAME = "table_name"; // 测试用的表名常量，用于模拟数据库表名
  private static final String ANY_NAME_1 = "name1"; // 测试用的列名常量1，用于模拟数据库列名
  private static final String ANY_NAME_2 = "name2"; // 测试用的列名常量2，用于模拟数据库列名
  private static final String ANY_NAME_3 = "name3"; // 测试用的列名常量3，用于模拟数据库列名
  private static final String ANY_NAME_4 = "name4"; // 测试用的列名常量4，用于模拟数据库列名
  private static final String ANY_NAME_5 = "name5"; // 测试用的列名常量5，用于模拟数据库列名
  private static final String ANY_TEXT_1 = "text1"; // 测试用的文本值常量1，用于模拟文本类型的数据
  private static final String ANY_TEXT_2 = "text2"; // 测试用的文本值常量2，用于模拟文本类型的数据
  private static final String ANY_TEXT_3 = "text3"; // 测试用的文本值常量3，用于模拟文本类型的数据
  private static final int ANY_INT_1 = 1; // 测试用的整数值常量1，用于模拟整数类型的数据
  private static final int ANY_INT_2 = 2; // 测试用的整数值常量2，用于模拟整数类型的数据
  private UpdateStatementHandler handler; // 被测试的UpdateStatementHandler实例，负责处理UPDATE语句的生成和绑定
  private Put put; // Put操作对象实例，用于构造测试用的插入或更新操作数据
  @Mock private Session session; // 使用Mockito模拟的Cassandra Session对象，用于测试数据库会话交互
  @Mock private PreparedStatement prepared; // 使用Mockito模拟的PreparedStatement对象，用于测试预编译语句
  @Mock private BoundStatement bound; // 使用Mockito模拟的BoundStatement对象，用于测试绑定参数后的语句

  @BeforeEach // JUnit5注解，标记在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 测试初始化方法，在每个测试方法执行前被调用，用于设置测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化所有使用@Mock注解的模拟对象，为测试准备mock对象

    handler = new UpdateStatementHandler(session); // 创建UpdateStatementHandler实例，传入模拟的session对象
  }

  private Put preparePut() { // 辅助方法：创建一个只有分区键的Put操作对象，用于测试不带聚类键的UPDATE语句
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键对象，使用文本类型，列名为ANY_NAME_1，值为ANY_TEXT_1
    return Put.newBuilder() // 使用Put构建器模式开始构建Put操作
        .namespace(ANY_NAMESPACE_NAME) // 设置操作的命名空间为ANY_NAMESPACE_NAME
        .table(ANY_TABLE_NAME) // 设置操作的表名为ANY_TABLE_NAME
        .partitionKey(partitionKey) // 设置分区键为partitionKey对象
        .intValue(ANY_NAME_2, ANY_INT_1) // 添加一个整数类型的列，列名为ANY_NAME_2，值为ANY_INT_1
        .intValue(ANY_NAME_3, ANY_INT_2) // 添加另一个整数类型的列，列名为ANY_NAME_3，值为ANY_INT_2
        .build(); // 构建并返回Put操作对象
  }

  private Put preparePutWithClusteringKey() { // 辅助方法：创建一个包含分区键和聚类键的Put操作对象，用于测试带聚类键的UPDATE语句
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键对象，使用文本类型，列名为ANY_NAME_1，值为ANY_TEXT_1
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键对象，使用文本类型，列名为ANY_NAME_2，值为ANY_TEXT_2
    return Put.newBuilder() // 使用Put构建器模式开始构建Put操作
        .namespace(ANY_NAMESPACE_NAME) // 设置操作的命名空间为ANY_NAMESPACE_NAME
        .table(ANY_TABLE_NAME) // 设置操作的表名为ANY_TABLE_NAME
        .partitionKey(partitionKey) // 设置分区键为partitionKey对象
        .clusteringKey(clusteringKey) // 设置聚类键为clusteringKey对象
        .intValue(ANY_NAME_3, ANY_INT_1) // 添加一个整数类型的列，列名为ANY_NAME_3，值为ANY_INT_1
        .build(); // 构建并返回Put操作对象
  }

  private Put preparePutWithReservedKeywords() { // 辅助方法：创建一个使用Cassandra保留关键字作为列名的Put操作对象，用于测试关键字转义功能
    Key partitionKey = Key.ofText("from", ANY_TEXT_1); // 创建分区键，使用Cassandra保留关键字"from"作为列名
    Key clusteringKey = Key.ofText("to", ANY_TEXT_2); // 创建聚类键，使用Cassandra保留关键字"to"作为列名
    return Put.newBuilder() // 使用Put构建器模式开始构建Put操作
        .namespace("keyspace") // 设置操作的命名空间为"keyspace"
        .table("table") // 设置操作的表名为"table"
        .partitionKey(partitionKey) // 设置分区键为partitionKey对象
        .clusteringKey(clusteringKey) // 设置聚类键为clusteringKey对象
        .intValue("one", ANY_INT_1) // 添加一个整数类型的列，列名为"one"（也是保留关键字），值为ANY_INT_1
        .build(); // 构建并返回Put操作对象
  }

  private void configureBehavior(String expected) { // 辅助方法：配置模拟对象的行为，设置session.prepare()和preparedStatement.bind()的返回值
    when(session.prepare(expected == null ? anyString() : expected)).thenReturn(prepared); // 设置session.prepare()方法的行为，当调用时返回预编译语句对象

    when(prepared.bind()).thenReturn(bound); // 设置preparedStatement.bind()方法的行为，当调用时返回绑定语句对象
    when(bound.setString(anyInt(), anyString())).thenReturn(bound); // 设置bound.setString()方法的行为，支持链式调用，返回bound对象自身
    when(bound.setInt(anyInt(), anyInt())).thenReturn(bound); // 设置bound.setInt()方法的行为，支持链式调用，返回bound对象自身
    when(bound.setConsistencyLevel(any(ConsistencyLevel.class))).thenReturn(bound); // 设置bound.setConsistencyLevel()方法的行为，支持链式调用，返回bound对象自身
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void prepare_PutOperationWithoutClusteringKeyGiven_ShouldPrepareProperQuery() { // 测试方法：验证当给定不带聚类键的Put操作时，handler.prepare()方法能正确生成UPDATE查询语句
    // Arrange // 测试准备阶段，设置测试数据和模拟对象的行为
    String expected = // 定义期望生成的UPDATE查询语句字符串
        Joiner.on(" ") // 使用Joiner工具，以空格作为分隔符连接字符串数组
            .skipNulls() // 跳过数组中的null值
            .join( // 将字符串数组连接成一个完整的UPDATE语句
                new String[] { // 定义UPDATE语句的各个组成部分
                  "UPDATE", // UPDATE关键字
                  ANY_NAMESPACE_NAME + "." + ANY_TABLE_NAME, // 表名（命名空间.表名）
                  "SET", // SET关键字，用于指定要更新的列
                  ANY_NAME_2 + "=?," + ANY_NAME_3 + "=?", // 要更新的列及其占位符（使用问号作为参数占位符）
                  "WHERE", // WHERE关键字，用于指定更新条件
                  ANY_NAME_1 + "=?;" // WHERE条件，使用分区键作为更新条件（以分号结束）
                });
    configureBehavior(expected); // 配置模拟对象的行为，使其返回预期的预编译语句
    put = preparePut(); // 准备测试用的Put操作对象（不带聚类键）

    // Act // 测试执行阶段，调用被测试的方法
    handler.prepare(put); // 调用handler.prepare()方法，传入Put操作对象，生成UPDATE查询语句

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(session).prepare(expected); // 验证session.prepare()方法是否被调用，且传入的参数是期望的UPDATE语句
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void prepare_SameQueryGivenTwice_SecondTimeShouldUseStatementCache() { // 测试方法：验证当两次执行相同的UPDATE查询时，第二次应该使用语句缓存，避免重复准备
    // Arrange // 测试准备阶段，设置测试数据和模拟对象的行为
    String expected = // 定义期望生成的UPDATE查询语句字符串
        Joiner.on(" ") // 使用Joiner工具，以空格作为分隔符连接字符串数组
            .skipNulls() // 跳过数组中的null值
            .join( // 将字符串数组连接成一个完整的UPDATE语句
                new String[] { // 定义UPDATE语句的各个组成部分
                  "UPDATE", // UPDATE关键字
                  ANY_NAMESPACE_NAME + "." + ANY_TABLE_NAME, // 表名（命名空间.表名）
                  "SET", // SET关键字，用于指定要更新的列
                  ANY_NAME_2 + "=?," + ANY_NAME_3 + "=?", // 要更新的列及其占位符
                  "WHERE", // WHERE关键字，用于指定更新条件
                  ANY_NAME_1 + "=?;" // WHERE条件，使用分区键作为更新条件
                });
    configureBehavior(expected); // 配置模拟对象的行为，使其返回预期的预编译语句
    put = preparePut(); // 准备测试用的Put操作对象

    // Act // 测试执行阶段，调用被测试的方法
    handler.prepare(put); // 第一次调用handler.prepare()方法，生成UPDATE查询语句
    handler.prepare(put); // 第二次调用handler.prepare()方法，传入相同的Put操作对象

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(session).prepare(expected); // 验证session.prepare()方法只被调用一次（因为第二次应该使用缓存）
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void prepare_PutOperationWithClusteringKeyGiven_ShouldPrepareProperQuery() { // 测试方法：验证当给定带聚类键的Put操作时，handler.prepare()方法能正确生成UPDATE查询语句
    // Arrange // 测试准备阶段，设置测试数据和模拟对象的行为
    String expected = // 定义期望生成的UPDATE查询语句字符串
        Joiner.on(" ") // 使用Joiner工具，以空格作为分隔符连接字符串数组
            .skipNulls() // 跳过数组中的null值
            .join( // 将字符串数组连接成一个完整的UPDATE语句
                new String[] { // 定义UPDATE语句的各个组成部分
                  "UPDATE", // UPDATE关键字
                  ANY_NAMESPACE_NAME + "." + ANY_TABLE_NAME, // 表名（命名空间.表名）
                  "SET", // SET关键字，用于指定要更新的列
                  ANY_NAME_3 + "=?", // 要更新的列及其占位符（只有一个列需要更新）
                  "WHERE", // WHERE关键字，用于指定更新条件
                  ANY_NAME_1 + "=?", // WHERE条件的第一部分：分区键条件
                  "AND", // AND关键字，用于连接多个WHERE条件
                  ANY_NAME_2 + "=?;" // WHERE条件的第二部分：聚类键条件（以分号结束）
                });
    configureBehavior(expected); // 配置模拟对象的行为，使其返回预期的预编译语句
    put = preparePutWithClusteringKey(); // 准备测试用的Put操作对象（带聚类键）

    // Act // 测试执行阶段，调用被测试的方法
    handler.prepare(put); // 调用handler.prepare()方法，传入Put操作对象，生成UPDATE查询语句

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(session).prepare(expected); // 验证session.prepare()方法是否被调用，且传入的参数是期望的UPDATE语句
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void prepare_PutOperationWithReservedKeywordsGiven_ShouldPrepareProperQuery() { // 测试方法：验证当给定使用保留关键字的Put操作时，handler.prepare()方法能正确转义关键字并生成UPDATE查询语句
    // Arrange // 测试准备阶段，设置测试数据和模拟对象的行为
    String expected = // 定义期望生成的UPDATE查询语句字符串
        Joiner.on(" ") // 使用Joiner工具，以空格作为分隔符连接字符串数组
            .skipNulls() // 跳过数组中的null值
            .join( // 将字符串数组连接成一个完整的UPDATE语句
                new String[] { // 定义UPDATE语句的各个组成部分
                  "UPDATE", // UPDATE关键字
                  "\"keyspace\"" + "." + "\"table\"", // 表名（使用双引号转义保留关键字）
                  "SET", // SET关键字，用于指定要更新的列
                  "\"one\"" + "=?", // 要更新的列及其占位符（使用双引号转义保留关键字"one"）
                  "WHERE", // WHERE关键字，用于指定更新条件
                  "\"from\"" + "=?", // WHERE条件的第一部分：分区键条件（使用双引号转义保留关键字"from"）
                  "AND", // AND关键字，用于连接多个WHERE条件
                  "\"to\"" + "=?;" // WHERE条件的第二部分：聚类键条件（使用双引号转义保留关键字"to"，以分号结束）
                });
    configureBehavior(expected); // 配置模拟对象的行为，使其返回预期的预编译语句
    put = preparePutWithReservedKeywords(); // 准备测试用的Put操作对象（使用保留关键字）

    // Act // 测试执行阶段，调用被测试的方法
    handler.prepare(put); // 调用handler.prepare()方法，传入Put操作对象，生成UPDATE查询语句

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(session).prepare(expected); // 验证session.prepare()方法是否被调用，且传入的参数是期望的UPDATE语句（关键字已正确转义）
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void prepare_PutOperationWithIfExistsGiven_ShouldPrepareProperQuery() { // 测试方法：验证当给定带PutIfExists条件的Put操作时，handler.prepare()方法能正确生成带IF EXISTS的UPDATE查询语句
    // Arrange // 测试准备阶段，设置测试数据和模拟对象的行为
    String expected = // 定义期望生成的UPDATE查询语句字符串
        Joiner.on(" ") // 使用Joiner工具，以空格作为分隔符连接字符串数组
            .skipNulls() // 跳过数组中的null值
            .join( // 将字符串数组连接成一个完整的UPDATE语句
                new String[] { // 定义UPDATE语句的各个组成部分
                  "UPDATE", // UPDATE关键字
                  ANY_NAMESPACE_NAME + "." + ANY_TABLE_NAME, // 表名（命名空间.表名）
                  "SET", // SET关键字，用于指定要更新的列
                  ANY_NAME_3 + "=?", // 要更新的列及其占位符
                  "WHERE", // WHERE关键字，用于指定更新条件
                  ANY_NAME_1 + "=?", // WHERE条件的第一部分：分区键条件
                  "AND", // AND关键字，用于连接多个WHERE条件
                  ANY_NAME_2 + "=?", // WHERE条件的第二部分：聚类键条件
                  "IF EXISTS;" // IF EXISTS条件，表示仅当记录存在时才执行更新（以分号结束）
                });
    configureBehavior(expected); // 配置模拟对象的行为，使其返回预期的预编译语句
    put = // 创建Put操作对象，并添加PutIfExists条件
        Put.newBuilder(preparePutWithClusteringKey()) // 使用preparePutWithClusteringKey()的结果作为基础
            .condition(ConditionBuilder.putIfExists()) // 添加PutIfExists条件（仅当记录存在时执行）
            .build(); // 构建Put操作对象

    // Act // 测试执行阶段，调用被测试的方法
    handler.prepare(put); // 调用handler.prepare()方法，传入Put操作对象，生成UPDATE查询语句

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(session).prepare(expected); // 验证session.prepare()方法是否被调用，且传入的参数是期望的UPDATE语句（包含IF EXISTS条件）
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void prepare_PutOperationWithIfGiven_ShouldPrepareProperQuery() { // 测试方法：验证当给定带PutIf条件的Put操作时，handler.prepare()方法能正确生成带复杂IF条件的UPDATE查询语句
    // Arrange // 测试准备阶段，设置测试数据和模拟对象的行为
    String expected = // 定义期望生成的UPDATE查询语句字符串
        Joiner.on(" ") // 使用Joiner工具，以空格作为分隔符连接字符串数组
            .skipNulls() // 跳过数组中的null值
            .join( // 将字符串数组连接成一个完整的UPDATE语句
                new String[] { // 定义UPDATE语句的各个组成部分
                  "UPDATE", // UPDATE关键字
                  ANY_NAMESPACE_NAME + "." + ANY_TABLE_NAME, // 表名（命名空间.表名）
                  "SET", // SET关键字，用于指定要更新的列
                  ANY_NAME_3 + "=?", // 要更新的列及其占位符
                  "WHERE", // WHERE关键字，用于指定更新条件
                  ANY_NAME_1 + "=?", // WHERE条件的第一部分：分区键条件
                  "AND", // AND关键字，用于连接多个WHERE条件
                  ANY_NAME_2 + "=?", // WHERE条件的第二部分：聚类键条件
                  "IF", // IF关键字，表示开始条件表达式
                  ANY_NAME_4 + "=?", // IF条件的第一部分：等于条件
                  "AND", // AND关键字，用于连接多个IF条件
                  ANY_NAME_4 + "!=?", // IF条件的第二部分：不等于条件
                  "AND", // AND关键字，用于连接多个IF条件
                  ANY_NAME_4 + ">?", // IF条件的第三部分：大于条件
                  "AND", // AND关键字，用于连接多个IF条件
                  ANY_NAME_4 + ">=?", // IF条件的第四部分：大于等于条件
                  "AND", // AND关键字，用于连接多个IF条件
                  ANY_NAME_4 + "<?", // IF条件的第五部分：小于条件
                  "AND", // AND关键字，用于连接多个IF条件
                  ANY_NAME_4 + "<=?;" // IF条件的第六部分：小于等于条件（以分号结束）
                });
    configureBehavior(expected); // 配置模拟对象的行为，使其返回预期的预编译语句
    put = // 创建Put操作对象，并添加复杂的PutIf条件
        Put.newBuilder(preparePutWithClusteringKey()) // 使用preparePutWithClusteringKey()的结果作为基础
            .condition( // 添加条件表达式
                ConditionBuilder.putIf(ConditionBuilder.column(ANY_NAME_4).isEqualToInt(ANY_INT_2)) // 创建等于条件
                    .and(ConditionBuilder.column(ANY_NAME_4).isNotEqualToInt(ANY_INT_2)) // 添加不等于条件
                    .and(ConditionBuilder.column(ANY_NAME_4).isGreaterThanInt(ANY_INT_2)) // 添加大于条件
                    .and(ConditionBuilder.column(ANY_NAME_4).isGreaterThanOrEqualToInt(ANY_INT_2)) // 添加大于等于条件
                    .and(ConditionBuilder.column(ANY_NAME_4).isLessThanInt(ANY_INT_2)) // 添加小于条件
                    .and(ConditionBuilder.column(ANY_NAME_4).isLessThanOrEqualToInt(ANY_INT_2)) // 添加小于等于条件
                    .build()) // 构建条件表达式
            .build(); // 构建Put操作对象

    // Act // 测试执行阶段，调用被测试的方法
    handler.prepare(put); // 调用handler.prepare()方法，传入Put操作对象，生成UPDATE查询语句

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(session).prepare(expected); // 验证session.prepare()方法是否被调用，且传入的参数是期望的UPDATE语句（包含复杂的IF条件）
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void prepare_PutOperationWithIfExistsGiven_ShouldCallAccept() { // 测试方法：验证当给定带PutIfExists条件的Put操作时，handler.prepare()方法会调用PutIfExists的accept()方法来处理条件
    // Arrange // 测试准备阶段，设置测试数据和模拟对象的行为
    configureBehavior(null); // 配置模拟对象的行为（传入null表示不关心具体查询语句）
    put = preparePutWithClusteringKey(); // 准备测试用的Put操作对象
    PutIfExists putIfExists = Mockito.spy(ConditionBuilder.putIfExists()); // 创建PutIfExists条件的spy对象（用于验证方法调用）
    put = Put.newBuilder(put).condition(putIfExists).build(); // 创建Put操作对象，并添加PutIfExists条件

    // Act // 测试执行阶段，调用被测试的方法
    handler.prepare(put); // 调用handler.prepare()方法，传入Put操作对象

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(putIfExists).accept(any(ConditionSetter.class)); // 验证putIfExists.accept()方法是否被调用，且传入的是ConditionSetter类型的参数
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void prepare_PutOperationWithIfGiven_ShouldCallAccept() { // 测试方法：验证当给定带PutIf条件的Put操作时，handler.prepare()方法会调用PutIf的accept()方法来处理条件
    // Arrange // 测试准备阶段，设置测试数据和模拟对象的行为
    configureBehavior(null); // 配置模拟对象的行为（传入null表示不关心具体查询语句）
    put = preparePutWithClusteringKey(); // 准备测试用的Put操作对象
    PutIf putIf = // 创建PutIf条件的spy对象（用于验证方法调用）
        Mockito.spy( // 使用Mockito创建spy对象
            ConditionBuilder.putIf(ConditionBuilder.column(ANY_NAME_4).isEqualToInt(ANY_INT_2)) // 创建等于条件
                .build()); // 构建条件表达式
    put = Put.newBuilder(put).condition(putIf).build(); // 创建Put操作对象，并添加PutIf条件

    // Act // 测试执行阶段，调用被测试的方法
    handler.prepare(put); // 调用handler.prepare()方法，传入Put操作对象

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(putIf).accept(any(ConditionSetter.class)); // 验证putIf.accept()方法是否被调用，且传入的是ConditionSetter类型的参数
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void bind_PutOperationGiven_ShouldBindProperly() { // 测试方法：验证handler.bind()方法能正确地将Put操作的参数绑定到PreparedStatement上
    // Arrange // 测试准备阶段，设置测试数据和模拟对象的行为
    configureBehavior(null); // 配置模拟对象的行为（传入null表示不关心具体查询语句）
    put = preparePutWithClusteringKey(); // 准备测试用的Put操作对象（带聚类键）

    // Act // 测试执行阶段，调用被测试的方法
    handler.bind(prepared, put); // 调用handler.bind()方法，将Put操作的参数绑定到预编译语句上

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(bound).setInt(0, ANY_INT_1); // 验证bound.setInt(0, ANY_INT_1)是否被调用，将ANY_INT_1绑定到第0个参数位置
    verify(bound).setString(1, ANY_TEXT_1); // 验证bound.setString(1, ANY_TEXT_1)是否被调用，将ANY_TEXT_1绑定到第1个参数位置
    verify(bound).setString(2, ANY_TEXT_2); // 验证bound.setString(2, ANY_TEXT_2)是否被调用，将ANY_TEXT_2绑定到第2个参数位置
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void bind_PutOperationWithIfGiven_ShouldBindProperly() { // 测试方法：验证handler.bind()方法能正确地将带PutIf条件的Put操作的参数绑定到PreparedStatement上
    // Arrange // 测试准备阶段，设置测试数据和模拟对象的行为
    configureBehavior(null); // 配置模拟对象的行为（传入null表示不关心具体查询语句）
    put = // 创建Put操作对象，并添加PutIf条件
        Put.newBuilder(preparePutWithClusteringKey()) // 使用preparePutWithClusteringKey()的结果作为基础
            .condition( // 添加条件表达式
                ConditionBuilder.putIf(ConditionBuilder.column(ANY_NAME_4).isEqualToInt(ANY_INT_2)) // 创建等于条件
                    .and(ConditionBuilder.column(ANY_NAME_5).isEqualToText(ANY_TEXT_3)) // 添加文本等于条件
                    .build()) // 构建条件表达式
            .build(); // 构建Put操作对象

    // Act // 测试执行阶段，调用被测试的方法
    handler.bind(prepared, put); // 调用handler.bind()方法，将Put操作的参数绑定到预编译语句上

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(bound).setInt(0, ANY_INT_1); // 验证bound.setInt(0, ANY_INT_1)是否被调用，将ANY_INT_1绑定到第0个参数位置
    verify(bound).setString(1, ANY_TEXT_1); // 验证bound.setString(1, ANY_TEXT_1)是否被调用，将ANY_TEXT_1绑定到第1个参数位置
    verify(bound).setString(2, ANY_TEXT_2); // 验证bound.setString(2, ANY_TEXT_2)是否被调用，将ANY_TEXT_2绑定到第2个参数位置
    verify(bound).setInt(3, ANY_INT_2); // 验证bound.setInt(3, ANY_INT_2)是否被调用，将ANY_INT_2绑定到第3个参数位置（IF条件的参数）
    verify(bound).setString(4, ANY_TEXT_3); // 验证bound.setString(4, ANY_TEXT_3)是否被调用，将ANY_TEXT_3绑定到第4个参数位置（IF条件的参数）
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void bind_PutOperationWithNullValueGiven_ShouldBindProperly() { // 测试方法：验证handler.bind()方法能正确地将包含NULL值的Put操作的参数绑定到PreparedStatement上
    // Arrange // 测试准备阶段，设置测试数据和模拟对象的行为
    configureBehavior(null); // 配置模拟对象的行为（传入null表示不关心具体查询语句）
    put = Put.newBuilder(preparePutWithClusteringKey()).intValue(ANY_NAME_3, null).build(); // 创建Put操作对象，并将ANY_NAME_3列的值设为null

    // Act // 测试执行阶段，调用被测试的方法
    handler.bind(prepared, put); // 调用handler.bind()方法，将Put操作的参数绑定到预编译语句上

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(bound).setToNull(0); // 验证bound.setToNull(0)是否被调用，将第0个参数位置设置为NULL
    verify(bound).setString(1, ANY_TEXT_1); // 验证bound.setString(1, ANY_TEXT_1)是否被调用，将ANY_TEXT_1绑定到第1个参数位置
    verify(bound).setString(2, ANY_TEXT_2); // 验证bound.setString(2, ANY_TEXT_2)是否被调用，将ANY_TEXT_2绑定到第2个参数位置
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void setConsistency_PutOperationWithStrongConsistencyGiven_ShouldPrepareWithQuorum() { // 测试方法：验证当给定强一致性（SEQUENTIAL）的Put操作时，handler.setConsistency()方法会设置Cassandra的QUORUM一致性级别
    // Arrange // 测试准备阶段，设置测试数据和模拟对象的行为
    configureBehavior(null); // 配置模拟对象的行为（传入null表示不关心具体查询语句）
    put = Put.newBuilder(preparePutWithClusteringKey()).consistency(Consistency.SEQUENTIAL).build(); // 创建Put操作对象，并设置一致性级别为SEQUENTIAL（强一致性）

    // Act // 测试执行阶段，调用被测试的方法
    handler.setConsistency(bound, put); // 调用handler.setConsistency()方法，设置一致性级别

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(bound).setConsistencyLevel(ConsistencyLevel.QUORUM); // 验证bound.setConsistencyLevel(ConsistencyLevel.QUORUM)是否被调用，设置一致性级别为QUORUM
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void setConsistency_PutOperationWithEventualConsistencyGiven_ShouldPrepareWithOne() { // 测试方法：验证当给定最终一致性（EVENTUAL）的Put操作时，handler.setConsistency()方法会设置Cassandra的ONE一致性级别
    // Arrange // 测试准备阶段，设置测试数据和模拟对象的行为
    configureBehavior(null); // 配置模拟对象的行为（传入null表示不关心具体查询语句）
    put = Put.newBuilder(preparePutWithClusteringKey()).consistency(Consistency.EVENTUAL).build(); // 创建Put操作对象，并设置一致性级别为EVENTUAL（最终一致性）

    // Act // 测试执行阶段，调用被测试的方法
    handler.setConsistency(bound, put); // 调用handler.setConsistency()方法，设置一致性级别

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(bound).setConsistencyLevel(ConsistencyLevel.ONE); // 验证bound.setConsistencyLevel(ConsistencyLevel.ONE)是否被调用，设置一致性级别为ONE
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void // 测试方法注解开始，方法名跨多行
      setConsistency_PutOperationWithLinearizableConsistencyGiven_ShouldPrepareWithQuorum() { // 测试方法：验证当给定线性化一致性（LINEARIZABLE）的Put操作时，handler.setConsistency()方法会设置Cassandra的QUORUM一致性级别
    // Arrange // 测试准备阶段，设置测试数据和模拟对象的行为
    configureBehavior(null); // 配置模拟对象的行为（传入null表示不关心具体查询语句）
    put = // 创建Put操作对象，并设置一致性级别为LINEARIZABLE（线性化一致性）
        Put.newBuilder(preparePutWithClusteringKey()).consistency(Consistency.LINEARIZABLE).build();

    // Act // 测试执行阶段，调用被测试的方法
    handler.setConsistency(bound, put); // 调用handler.setConsistency()方法，设置一致性级别

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(bound).setConsistencyLevel(ConsistencyLevel.QUORUM); // 验证bound.setConsistencyLevel(ConsistencyLevel.QUORUM)是否被调用，设置一致性级别为QUORUM
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void setConsistency_PutOperationWithIfExistsGiven_ShouldPrepareWithQuorumAndSerial() { // 测试方法：验证当给定带PutIfExists条件的Put操作时，handler.setConsistency()方法会同时设置Cassandra的QUORUM一致性级别和SERIAL序列一致性级别
    // Arrange // 测试准备阶段，设置测试数据和模拟对象的行为
    configureBehavior(null); // 配置模拟对象的行为（传入null表示不关心具体查询语句）
    put = // 创建Put操作对象，并添加PutIfExists条件和最终一致性级别
        Put.newBuilder(preparePutWithClusteringKey()) // 使用preparePutWithClusteringKey()的结果作为基础
            .condition(ConditionBuilder.putIfExists()) // 添加PutIfExists条件
            .consistency(Consistency.EVENTUAL) // 设置一致性级别为EVENTUAL（最终一致性）
            .build(); // 构建Put操作对象

    // Act // 测试执行阶段，调用被测试的方法
    handler.setConsistency(bound, put); // 调用handler.setConsistency()方法，设置一致性级别

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(bound).setConsistencyLevel(ConsistencyLevel.QUORUM); // 验证bound.setConsistencyLevel(ConsistencyLevel.QUORUM)是否被调用，设置一致性级别为QUORUM
    verify(bound).setSerialConsistencyLevel(ConsistencyLevel.SERIAL); // 验证bound.setSerialConsistencyLevel(ConsistencyLevel.SERIAL)是否被调用，设置序列一致性级别为SERIAL
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void setConsistency_PutOperationWithIfGiven_ShouldPrepareWithQuorumAndSerial() { // 测试方法：验证当给定带PutIf条件的Put操作时，handler.setConsistency()方法会同时设置Cassandra的QUORUM一致性级别和SERIAL序列一致性级别
    // Arrange // 测试准备阶段，设置测试数据和模拟对象的行为
    configureBehavior(null); // 配置模拟对象的行为（传入null表示不关心具体查询语句）
    put = // 创建Put操作对象，并添加PutIf条件和最终一致性级别
        Put.newBuilder(preparePutWithClusteringKey()) // 使用preparePutWithClusteringKey()的结果作为基础
            .condition( // 添加条件表达式
                ConditionBuilder.putIf(ConditionBuilder.column(ANY_NAME_4).isEqualToInt(ANY_INT_2)) // 创建等于条件
                    .build()) // 构建条件表达式
            .consistency(Consistency.EVENTUAL) // 设置一致性级别为EVENTUAL（最终一致性）
            .build(); // 构建Put操作对象

    // Act // 测试执行阶段，调用被测试的方法
    handler.setConsistency(bound, put); // 调用handler.setConsistency()方法，设置一致性级别

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(bound).setConsistencyLevel(ConsistencyLevel.QUORUM); // 验证bound.setConsistencyLevel(ConsistencyLevel.QUORUM)是否被调用，设置一致性级别为QUORUM
    verify(bound).setSerialConsistencyLevel(ConsistencyLevel.SERIAL); // 验证bound.setSerialConsistencyLevel(ConsistencyLevel.SERIAL)是否被调用，设置序列一致性级别为SERIAL
  }

  /** Unit testing for checkArgument() method is covered in InsertStatementHandlerTest */ // Javadoc注释：说明checkArgument()方法的单元测试已在InsertStatementHandlerTest中覆盖
  @Test // JUnit5注解，标记这是一个测试方法
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试方法：验证当传入null参数时，UpdateStatementHandler构造函数会抛出NullPointerException异常
    // Act Assert // 测试执行和断言阶段合并
    assertThatThrownBy(() -> new UpdateStatementHandler(null)) // 使用AssertJ验证调用构造函数传入null时会抛出异常
        .isInstanceOf(NullPointerException.class); // 验证抛出的异常类型是NullPointerException
  }
}