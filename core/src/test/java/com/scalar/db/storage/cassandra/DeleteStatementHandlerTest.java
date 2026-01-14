package com.scalar.db.storage.cassandra;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.datastax.driver.core.BoundStatement;
import com.datastax.driver.core.ConsistencyLevel;
import com.datastax.driver.core.PreparedStatement;
import com.datastax.driver.core.Session;
import com.google.common.base.Joiner;
import com.scalar.db.api.ConditionBuilder;
import com.scalar.db.api.Consistency;
import com.scalar.db.api.Delete;
import com.scalar.db.api.DeleteIf;
import com.scalar.db.api.DeleteIfExists;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.io.Key;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class DeleteStatementHandlerTest { // 测试类，用于验证DeleteStatementHandler类的行为，包括SQL语句的prepare、bind和一致性级别设置等功能
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 测试用的命名空间名称常量
  private static final String ANY_TABLE_NAME = "table_name"; // 测试用的表名常量
  private static final String ANY_NAME_1 = "name1"; // 测试用的列名常量1
  private static final String ANY_NAME_2 = "name2"; // 测试用的列名常量2
  private static final String ANY_NAME_3 = "name3"; // 测试用的列名常量3
  private static final String ANY_NAME_4 = "name4"; // 测试用的列名常量4
  private static final String ANY_TEXT_1 = "text1"; // 测试用的文本值1
  private static final String ANY_TEXT_2 = "text2"; // 测试用的文本值2
  private static final String ANY_TEXT_3 = "text3"; // 测试用的文本值3
  private static final int ANY_INT_1 = 1; // 测试用的整数值1
  private static final int ANY_INT_2 = 2; // 测试用的整数值2
  private DeleteStatementHandler handler; // 被测试的DeleteStatementHandler实例
  private Delete del; // 测试用的Delete操作对象
  @Mock private Session session; // Mock的Cassandra Session对象，用于模拟数据库会话
  @Mock private PreparedStatement prepared; // Mock的PreparedStatement对象，用于模拟预编译语句
  @Mock private BoundStatement bound; // Mock的BoundStatement对象，用于模拟绑定参数的语句

  @BeforeEach
  public void setUp() throws Exception { // 测试方法执行前的初始化方法，用于初始化Mock对象和被测试的handler实例
    MockitoAnnotations.openMocks(this).close(); // 初始化Mock注解，自动注入所有@Mock标记的字段

    handler = new DeleteStatementHandler(session); // 创建DeleteStatementHandler实例，传入mock的session
  }

  private Delete prepareDelete() { // 辅助方法：创建一个不带聚簇键的Delete操作对象
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用文本类型
    return Delete.newBuilder() // 使用Builder模式创建Delete对象
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .build(); // 构建Delete对象
  }

  private Delete prepareDeleteWithClusteringKey() { // 辅助方法：创建一个带聚簇键的Delete操作对象
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚簇键
    return Delete.newBuilder() // 使用Builder模式创建Delete对象
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚簇键
        .build(); // 构建Delete对象
  }

  private Delete prepareDeleteWithReservedKeywords() { // 辅助方法：创建一个使用Cassandra保留关键字的Delete操作对象，用于测试关键字转义
    Key partitionKey = Key.ofText("from", ANY_TEXT_1); // 创建分区键，使用Cassandra保留关键字"from"作为列名
    Key clusteringKey = Key.ofText("to", ANY_TEXT_2); // 创建聚簇键，使用Cassandra保留关键字"to"作为列名
    return Delete.newBuilder() // 使用Builder模式创建Delete对象
        .namespace("keyspace") // 设置命名空间
        .table("table") // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚簇键
        .build(); // 构建Delete对象
  }

  private void configureBehavior(String expected) { // 辅助方法：配置Mock对象的行为，用于模拟Cassandra驱动的响应
    when(session.prepare(expected == null ? anyString() : expected)).thenReturn(prepared); // 当session.prepare被调用时，返回mock的prepared对象

    when(prepared.bind()).thenReturn(bound); // 当prepared.bind被调用时，返回mock的bound对象
    when(bound.setString(anyInt(), anyString())).thenReturn(bound); // 当bound.setString被调用时，返回bound对象本身（支持链式调用）
    when(bound.setInt(anyInt(), anyInt())).thenReturn(bound); // 当bound.setInt被调用时，返回bound对象本身
    when(bound.setConsistencyLevel(any(ConsistencyLevel.class))).thenReturn(bound); // 当bound.setConsistencyLevel被调用时，返回bound对象本身
  }

  @Test
  public void prepare_DeleteOperationWithoutClusteringKeyGiven_ShouldPrepareProperQuery() { // 测试方法：验证不带聚簇键的Delete操作能生成正确的CQL DELETE语句
    // Arrange
    String expected = // 构建期望的CQL DELETE语句字符串
        Joiner.on(" ") // 使用空格连接字符串
            .skipNulls() // 跳过null值
            .join( // 连接以下字符串数组
                new String[] {
                  "DELETE", // DELETE关键字
                  "FROM", // FROM关键字
                  ANY_NAMESPACE_NAME + "." + ANY_TABLE_NAME, // 完整的表名（命名空间.表名）
                  "WHERE", // WHERE关键字
                  ANY_NAME_1 + "=?;" // WHERE条件，使用参数占位符
                });
    configureBehavior(expected); // 配置Mock对象的行为
    del = prepareDelete(); // 创建测试用的Delete对象

    // Act
    handler.prepare(del); // 调用被测试的prepare方法

    // Assert
    verify(session).prepare(expected); // 验证session.prepare方法被调用，且传入的参数与期望的CQL语句一致
  }

  @Test
  public void prepare_SameQueryGivenTwice_SecondTimeShouldUseStatementCache() { // 测试方法：验证相同的查询第二次执行时会使用语句缓存，避免重复prepare
    // Arrange
    String expected = // 构建期望的CQL DELETE语句字符串
        Joiner.on(" ") // 使用空格连接字符串
            .skipNulls() // 跳过null值
            .join( // 连接以下字符串数组
                new String[] {
                  "DELETE", // DELETE关键字
                  "FROM", // FROM关键字
                  ANY_NAMESPACE_NAME + "." + ANY_TABLE_NAME, // 完整的表名
                  "WHERE", // WHERE关键字
                  ANY_NAME_1 + "=?;" // WHERE条件
                });
    configureBehavior(expected); // 配置Mock对象的行为
    del = prepareDelete(); // 创建测试用的Delete对象

    // Act
    handler.prepare(del); // 第一次调用prepare方法
    handler.prepare(del); // 第二次调用prepare方法，应该使用缓存

    // Assert
    verify(session).prepare(expected); // 验证session.prepare方法只被调用了一次，说明第二次使用了缓存
  }

  @Test
  public void prepare_DeleteOperationWithClusteringKeyGiven_ShouldPrepareProperQuery() { // 测试方法：验证带聚簇键的Delete操作能生成正确的CQL DELETE语句
    // Arrange
    String expected = // 构建期望的CQL DELETE语句字符串
        Joiner.on(" ") // 使用空格连接字符串
            .skipNulls() // 跳过null值
            .join( // 连接以下字符串数组
                new String[] {
                  "DELETE", // DELETE关键字
                  "FROM", // FROM关键字
                  ANY_NAMESPACE_NAME + "." + ANY_TABLE_NAME, // 完整的表名
                  "WHERE", // WHERE关键字
                  ANY_NAME_1 + "=?", // 分区键条件
                  "AND", // AND操作符
                  ANY_NAME_2 + "=?;" // 聚簇键条件
                });
    configureBehavior(expected); // 配置Mock对象的行为
    del = prepareDeleteWithClusteringKey(); // 创建带聚簇键的Delete对象

    // Act
    handler.prepare(del); // 调用被测试的prepare方法

    // Assert
    verify(session).prepare(expected); // 验证生成的CQL语句包含分区键和聚簇键的条件
  }

  @Test
  public void prepare_DeleteOperationWithReservedKeywordsGiven_ShouldPrepareProperQuery() { // 测试方法：验证使用保留关键字的列名能被正确转义
    // Arrange
    String expected = // 构建期望的CQL DELETE语句字符串
        Joiner.on(" ") // 使用空格连接字符串
            .skipNulls() // 跳过null值
            .join( // 连接以下字符串数组
                new String[] {
                  "DELETE", // DELETE关键字
                  "FROM", // FROM关键字
                  "\"keyspace\"" + "." + "\"table\"", // 命名空间和表名都用双引号转义
                  "WHERE", // WHERE关键字
                  "\"from\"" + "=?", // 保留关键字"from"用双引号转义
                  "AND", // AND操作符
                  "\"to\"" + "=?;" // 保留关键字"to"用双引号转义
                });
    configureBehavior(expected); // 配置Mock对象的行为
    del = prepareDeleteWithReservedKeywords(); // 创建使用保留关键字的Delete对象

    // Act
    handler.prepare(del); // 调用被测试的prepare方法

    // Assert
    verify(session).prepare(expected); // 验证保留关键字被正确转义为双引号包裹的形式
  }

  @Test
  public void prepare_DeleteOperationWithIfExistsGiven_ShouldPrepareProperQuery() { // 测试方法：验证带IF EXISTS条件的Delete操作能生成正确的CQL语句
    // Arrange
    String expected = // 构建期望的CQL DELETE语句字符串
        Joiner.on(" ") // 使用空格连接字符串
            .skipNulls() // 跳过null值
            .join( // 连接以下字符串数组
                new String[] {
                  "DELETE", // DELETE关键字
                  "FROM", // FROM关键字
                  ANY_NAMESPACE_NAME + "." + ANY_TABLE_NAME, // 完整的表名
                  "WHERE", // WHERE关键字
                  ANY_NAME_1 + "=?", // 分区键条件
                  "AND", // AND操作符
                  ANY_NAME_2 + "=?", // 聚簇键条件
                  "IF EXISTS;" // IF EXISTS条件，表示只有记录存在时才删除
                });
    configureBehavior(expected); // 配置Mock对象的行为
    del = // 创建带IF EXISTS条件的Delete对象
        Delete.newBuilder(prepareDeleteWithClusteringKey()) // 基于带聚簇键的Delete对象构建
            .condition(ConditionBuilder.deleteIfExists()) // 添加IF EXISTS条件
            .build(); // 构建Delete对象

    // Act
    handler.prepare(del); // 调用被测试的prepare方法

    // Assert
    verify(session).prepare(expected); // 验证生成的CQL语句包含IF EXISTS条件
  }

  @Test
  public void prepare_DeleteOperationWithIfGiven_ShouldPrepareProperQuery() { // 测试方法：验证带自定义条件的Delete操作能生成正确的CQL语句
    // Arrange
    String expected = // 构建期望的CQL DELETE语句字符串
        Joiner.on(" ") // 使用空格连接字符串
            .skipNulls() // 跳过null值
            .join( // 连接以下字符串数组
                new String[] {
                  "DELETE", // DELETE关键字
                  "FROM", // FROM关键字
                  ANY_NAMESPACE_NAME + "." + ANY_TABLE_NAME, // 完整的表名
                  "WHERE", // WHERE关键字
                  ANY_NAME_1 + "=?", // 分区键条件
                  "AND", // AND操作符
                  ANY_NAME_2 + "=?", // 聚簇键条件
                  "IF", // IF关键字，开始条件表达式
                  ANY_NAME_3 + "=?", // 第一个条件：列3等于整数1
                  "AND", // AND操作符
                  ANY_NAME_4 + "=?;" // 第二个条件：列4等于文本3
                });
    configureBehavior(expected); // 配置Mock对象的行为
    del = // 创建带自定义条件的Delete对象
        Delete.newBuilder(prepareDeleteWithClusteringKey()) // 基于带聚簇键的Delete对象构建
            .condition( // 设置删除条件
                ConditionBuilder.deleteIf( // 创建DELETE IF条件
                        ConditionBuilder.column(ANY_NAME_3).isEqualToInt(ANY_INT_1)) // 列3等于整数1
                    .and(ConditionBuilder.column(ANY_NAME_4).isEqualToText(ANY_TEXT_3)) // 并且列4等于文本3
                    .build()) // 构建条件对象
            .build(); // 构建Delete对象

    // Act
    handler.prepare(del); // 调用被测试的prepare方法

    // Assert
    verify(session).prepare(expected); // 验证生成的CQL语句包含完整的IF条件表达式
  }

  @Test
  public void prepare_DeleteOperationWithIfExistsGiven_ShouldCallAccept() { // 测试方法：验证带IF EXISTS条件的Delete操作会调用DeleteIfExists的accept方法
    // Arrange
    configureBehavior(null); // 配置Mock对象的行为，传入null表示不检查具体的CQL语句
    del = prepareDeleteWithClusteringKey(); // 创建带聚簇键的Delete对象
    DeleteIfExists deleteIfExists = spy(ConditionBuilder.deleteIfExists()); // 创建spy的DeleteIfExists对象，用于验证方法调用
    del = Delete.newBuilder(del).condition(deleteIfExists).build(); // 将IF EXISTS条件添加到Delete对象

    // Act
    handler.prepare(del); // 调用被测试的prepare方法

    // Assert
    verify(deleteIfExists).accept(any(ConditionSetter.class)); // 验证DeleteIfExists的accept方法被调用，且传入了ConditionSetter对象
  }

  @Test
  public void prepare_DeleteOperationWithIfGiven_ShouldCallAccept() { // 测试方法：验证带自定义条件的Delete操作会调用DeleteIf的accept方法
    // Arrange
    configureBehavior(null); // 配置Mock对象的行为
    del = prepareDeleteWithClusteringKey(); // 创建带聚簇键的Delete对象
    DeleteIf deleteIf = // 创建spy的DeleteIf对象
        spy(
            ConditionBuilder.deleteIf(ConditionBuilder.column(ANY_NAME_4).isEqualToInt(ANY_INT_2)) // 列4等于整数2
                .build()); // 构建条件对象
    del = Delete.newBuilder(del).condition(deleteIf).build(); // 将IF条件添加到Delete对象

    // Act
    handler.prepare(del); // 调用被测试的prepare方法

    // Assert
    verify(deleteIf).accept(any(ConditionSetter.class)); // 验证DeleteIf的accept方法被调用，且传入了ConditionSetter对象
  }

  @Test
  public void bind_DeleteOperationGiven_ShouldBindProperly() { // 测试方法：验证Delete操作的参数能正确绑定到BoundStatement
    // Arrange
    configureBehavior(null); // 配置Mock对象的行为
    del = prepareDeleteWithClusteringKey(); // 创建带聚簇键的Delete对象

    // Act
    handler.bind(prepared, del); // 调用被测试的bind方法，将Delete操作的参数绑定到PreparedStatement

    // Assert
    verify(bound).setString(0, ANY_TEXT_1); // 验证第一个参数（索引0）被设置为ANY_TEXT_1（分区键值）
    verify(bound).setString(1, ANY_TEXT_2); // 验证第二个参数（索引1）被设置为ANY_TEXT_2（聚簇键值）
  }

  @Test
  public void bind_DeleteOperationWithIfGiven_ShouldBindProperly() { // 测试方法：验证带条件的Delete操作的参数能正确绑定到BoundStatement
    // Arrange
    configureBehavior(null); // 配置Mock对象的行为
    del = // 创建带条件的Delete对象
        Delete.newBuilder(prepareDeleteWithClusteringKey()) // 基于带聚簇键的Delete对象构建
            .condition( // 设置删除条件
                ConditionBuilder.deleteIf( // 创建DELETE IF条件
                        ConditionBuilder.column(ANY_NAME_3).isEqualToInt(ANY_INT_1)) // 列3等于整数1
                    .and(ConditionBuilder.column(ANY_NAME_4).isEqualToText(ANY_TEXT_3)) // 并且列4等于文本3
                    .build()) // 构建条件对象
            .build(); // 构建Delete对象

    // Act
    handler.bind(prepared, del); // 调用被测试的bind方法

    // Assert
    verify(bound).setString(0, ANY_TEXT_1); // 验证第一个参数（索引0）被设置为ANY_TEXT_1（分区键值）
    verify(bound).setString(1, ANY_TEXT_2); // 验证第二个参数（索引1）被设置为ANY_TEXT_2（聚簇键值）
    verify(bound).setInt(2, ANY_INT_1); // 验证第三个参数（索引2）被设置为ANY_INT_1（条件值1）
    verify(bound).setString(3, ANY_TEXT_3); // 验证第四个参数（索引3）被设置为ANY_TEXT_3（条件值2）
  }

  @Test
  public void setConsistency_DeleteOperationWithStrongConsistencyGiven_ShouldBoundWithQuorum() { // 测试方法：验证强一致性（SEQUENTIAL）的Delete操作会使用QUORUM一致性级别
    // Arrange
    configureBehavior(null); // 配置Mock对象的行为
    del = // 创建强一致性的Delete对象
        Delete.newBuilder(prepareDeleteWithClusteringKey()) // 基于带聚簇键的Delete对象构建
            .consistency(Consistency.SEQUENTIAL) // 设置一致性级别为SEQUENTIAL（强一致性）
            .build(); // 构建Delete对象

    // Act
    handler.setConsistency(bound, del); // 调用被测试的setConsistency方法

    // Assert
    verify(bound).setConsistencyLevel(ConsistencyLevel.QUORUM); // 验证一致性级别被设置为QUORUM（大多数节点确认）
  }

  @Test
  public void setConsistency_DeleteOperationWithEventualConsistencyGiven_ShouldPrepareWithOne() { // 测试方法：验证最终一致性（EVENTUAL）的Delete操作会使用ONE一致性级别
    // Arrange
    configureBehavior(null); // 配置Mock对象的行为
    del = // 创建最终一致性的Delete对象
        Delete.newBuilder(prepareDeleteWithClusteringKey()) // 基于带聚簇键的Delete对象构建
            .consistency(Consistency.EVENTUAL) // 设置一致性级别为EVENTUAL（最终一致性）
            .build(); // 构建Delete对象

    // Act
    handler.setConsistency(bound, del); // 调用被测试的setConsistency方法

    // Assert
    verify(bound).setConsistencyLevel(ConsistencyLevel.ONE); // 验证一致性级别被设置为ONE（只需一个节点确认）
  }

  @Test
  public void
      setConsistency_DeleteOperationWithLinearizableConsistencyGiven_ShouldPrepareWithQuorum() { // 测试方法：验证线性化一致性（LINEARIZABLE）的Delete操作会使用QUORUM一致性级别
    // Arrange
    configureBehavior(null); // 配置Mock对象的行为
    del = // 创建线性化一致性的Delete对象
        Delete.newBuilder(prepareDeleteWithClusteringKey()) // 基于带聚簇键的Delete对象构建
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为LINEARIZABLE（线性化一致性）
            .build(); // 构建Delete对象

    // Act
    handler.setConsistency(bound, del); // 调用被测试的setConsistency方法

    // Assert
    verify(bound).setConsistencyLevel(ConsistencyLevel.QUORUM); // 验证一致性级别被设置为QUORUM
  }

  @Test
  public void setConsistency_DeleteOperationWithIfExistsGiven_ShouldPrepareWithQuorumAndSerial() { // 测试方法：验证带IF EXISTS条件的Delete操作会使用QUORUM一致性和SERIAL串行一致性
    // Arrange
    configureBehavior(null); // 配置Mock对象的行为
    del = // 创建带IF EXISTS条件的Delete对象
        Delete.newBuilder(prepareDeleteWithClusteringKey()) // 基于带聚簇键的Delete对象构建
            .condition(ConditionBuilder.deleteIfExists()) // 添加IF EXISTS条件
            .consistency(Consistency.EVENTUAL) // 即使设置为EVENTUAL一致性
            .build(); // 构建Delete对象

    // Act
    handler.setConsistency(bound, del); // 调用被测试的setConsistency方法

    // Assert
    verify(bound).setConsistencyLevel(ConsistencyLevel.QUORUM); // 验证一致性级别被强制设置为QUORUM（轻量级事务要求）
    verify(bound).setSerialConsistencyLevel(ConsistencyLevel.SERIAL); // 验证串行一致性级别被设置为SERIAL（用于轻量级事务）
  }

  @Test
  public void setConsistency_DeleteOperationWithIfGiven_ShouldPrepareWithQuorumAndSerial() { // 测试方法：验证带自定义条件的Delete操作会使用QUORUM一致性和SERIAL串行一致性
    // Arrange
    configureBehavior(null); // 配置Mock对象的行为
    del = // 创建带自定义条件的Delete对象
        Delete.newBuilder(prepareDeleteWithClusteringKey()) // 基于带聚簇键的Delete对象构建
            .condition( // 设置删除条件
                ConditionBuilder.deleteIf( // 创建DELETE IF条件
                        ConditionBuilder.column(ANY_NAME_3).isEqualToInt(ANY_INT_1)) // 列3等于整数1
                    .and(ConditionBuilder.column(ANY_NAME_4).isEqualToText(ANY_TEXT_3)) // 并且列4等于文本3
                    .build()) // 构建条件对象
            .consistency(Consistency.EVENTUAL) // 即使设置为EVENTUAL一致性
            .build(); // 构建Delete对象

    // Act
    handler.setConsistency(bound, del); // 调用被测试的setConsistency方法

    // Assert
    verify(bound).setConsistencyLevel(ConsistencyLevel.QUORUM); // 验证一致性级别被强制设置为QUORUM（轻量级事务要求）
    verify(bound).setSerialConsistencyLevel(ConsistencyLevel.SERIAL); // 验证串行一致性级别被设置为SERIAL（用于轻量级事务）
  }

  /** Unit testing for handle() method is covered in InsertStatementHandlerTest */
  @Test
  public void checkArgument_WrongOperationGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证传入错误的操作类型会抛出IllegalArgumentException异常
    // Arrange
    Operation operation = mock(Put.class); // 创建一个Put操作的Mock对象，不是Delete操作

    // Act Assert
    assertThatThrownBy(() -> StatementHandler.checkArgument(operation, Delete.class)) // 验证调用checkArgument时会抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型是IllegalArgumentException
  }

  @Test
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试方法：验证传入null给构造函数会抛出NullPointerException异常
    // Act Assert
    assertThatThrownBy(() -> new DeleteStatementHandler(null)) // 验证构造函数传入null时会抛出异常
        .isInstanceOf(NullPointerException.class); // 验证抛出的异常类型是NullPointerException
  }
}