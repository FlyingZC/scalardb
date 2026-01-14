package com.scalar.db.storage.jdbc.query;

import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.Column;
import com.scalar.db.io.Key;
import com.scalar.db.storage.jdbc.RdbEngineStrategy;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe // 线程安全注解，表示该类在多线程环境下可以安全使用
public class MergeQuery implements UpsertQuery { // 使用MERGE语句实现Upsert操作的查询类，适用于支持MERGE语法的数据库（如Oracle、SQL Server等）

  private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略，用于处理不同数据库的SQL语法差异
  private final String schema; // 数据库模式名称
  private final String table; // 表名称
  private final TableMetadata tableMetadata; // 表的元数据信息，包含列定义等
  private final Key partitionKey; // 分区键，用于标识数据分区
  private final Optional<Key> clusteringKey; // 聚集键，用于在分区内排序数据，可能为空
  private final Map<String, Column<?>> columns; // 要插入或更新的列及其值
  @Nullable private final String dualTableName; // 可选的dual表名，用于在某些数据库中创建临时数据源
  private final boolean semicolonAdded; // 是否在SQL语句末尾添加分号

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告，允许暴露内部可变对象引用
  public MergeQuery(Builder builder, @Nullable String dualTableName) { // 构造函数，接收Builder对象和可选的dual表名
    this(builder, dualTableName, false); // 调用另一个构造函数，默认不添加分号
  }

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告，允许暴露内部可变对象引用
  public MergeQuery(Builder builder, @Nullable String dualTableName, boolean semicolonAdded) { // 构造函数，接收Builder对象、可选的dual表名和是否添加分号标志
    rdbEngine = builder.rdbEngine; // 从Builder中获取关系型数据库引擎策略
    schema = builder.schema; // 从Builder中获取模式名
    table = builder.table; // 从Builder中获取表名
    tableMetadata = builder.tableMetadata; // 从Builder中获取表元数据
    partitionKey = builder.partitionKey; // 从Builder中获取分区键
    clusteringKey = builder.clusteringKey; // 从Builder中获取聚集键
    columns = builder.columns; // 从Builder中获取列映射
    this.dualTableName = dualTableName; // 设置dual表名
    this.semicolonAdded = semicolonAdded; // 设置是否添加分号标志
  }

  @Override
  public String sql() { // 生成MERGE SQL语句，实现Upsert操作（存在则更新，不存在则插入）
    List<String> enclosedKeyNames = new ArrayList<>(); // 创建列表存储被数据库引擎包装后的键名
    partitionKey.getColumns().forEach(v -> enclosedKeyNames.add(rdbEngine.enclose(v.getName()))); // 遍历分区键列，将每个列名用数据库引擎的标识符包装器包装后添加到列表
    clusteringKey.ifPresent( // 如果存在聚集键
        k -> k.getColumns().forEach(v -> enclosedKeyNames.add(rdbEngine.enclose(v.getName())))); // 遍历聚集键列，将每个列名用数据库引擎的标识符包装器包装后添加到列表

    List<String> enclosedValueNames = // 创建列表存储被数据库引擎包装后的值列名
        columns.keySet().stream().map(rdbEngine::enclose).collect(Collectors.toList()); // 将所有列名用数据库引擎的标识符包装器包装后收集到列表

    StringBuilder sql = new StringBuilder(); // 创建StringBuilder用于构建SQL语句
    sql.append("MERGE INTO ") // 追加MERGE INTO子句，指定目标表
        .append(rdbEngine.encloseFullTableName(schema, table)) // 追加完整的表名（包含模式和表名，并用包装器包装）
        .append(" t1 USING (SELECT ") // 追加USING子句，指定数据源表t2，t2通过SELECT子查询构建
        .append(makeUsingSelectSqlString(enclosedKeyNames)); // 追加SELECT子句的列部分，用于构建数据源
    if (dualTableName != null) { // 如果dual表名不为空
      sql.append(" FROM ").append(dualTableName); // 追加FROM子句，从dual表获取数据，用于某些不支持直接SELECT的数据库
    }
    sql.append(") t2 ON (").append(makePrimaryKeyConditionsSqlString(enclosedKeyNames)).append(")"); // 追加ON条件，指定主键匹配条件，用于判断记录是否存在
    if (!columns.isEmpty()) { // 如果有要更新的列
      sql.append(" WHEN MATCHED THEN UPDATE SET ") // 追加WHEN MATCHED子句，当记录存在时执行更新操作
          .append(makeUpdateSetSqlString(enclosedValueNames)); // 追加SET子句，指定要更新的列和占位符
    }
    sql.append(" WHEN NOT MATCHED THEN INSERT ") // 追加WHEN NOT MATCHED子句，当记录不存在时执行插入操作
        .append(makeInsertSqlString(enclosedKeyNames, enclosedValueNames)); // 追加INSERT子句，指定要插入的列和占位符
    if (semicolonAdded) { // 如果需要添加分号
      sql.append(";"); // 追加分号到SQL语句末尾
    }
    return sql.toString(); // 返回构建完成的SQL字符串
  }

  private String makeUsingSelectSqlString(List<String> enclosedKeyNames) { // 构建USING SELECT子句的列部分，为每个键生成带占位符的列名
    return enclosedKeyNames.stream().map(n -> "? " + n).collect(Collectors.joining(",")); // 将每个键名映射为"? 列名"格式，并用逗号连接
  }

  private String makePrimaryKeyConditionsSqlString(List<String> enclosedKeyNames) { // 构建主键匹配条件，用于ON子句
    return enclosedKeyNames.stream() // 遍历所有键名
        .map(n -> "t1." + n + "=t2." + n) // 将每个键名映射为"t1.列名=t2.列名"格式的条件
        .collect(Collectors.joining(" AND ")); // 用AND连接所有条件
  }

  private String makeUpdateSetSqlString(List<String> enclosedValueNames) { // 构建UPDATE SET子句，指定要更新的列
    return enclosedValueNames.stream().map(n -> n + "=?").collect(Collectors.joining(",")); // 将每个列名映射为"列名=?"格式，并用逗号连接
  }

  private String makeInsertSqlString( // 构建INSERT子句，指定要插入的列和值占位符
      List<String> enclosedKeyNames, List<String> enclosedValueNames) { // 接收键名列和值列名列表
    List<String> names = new ArrayList<>(enclosedKeyNames); // 创建新列表，初始化为键名列
    names.addAll(enclosedValueNames); // 将值列名添加到列表中，合并所有列名
    return "(" // 返回INSERT子句字符串
        + String.join(",", names) // 用逗号连接所有列名，形成列名列表
        + ") VALUES (" // 追加VALUES关键字
        + names.stream().map(n -> "?").collect(Collectors.joining(",")) // 为每个列生成一个占位符，并用逗号连接
        + ")"; // 闭合VALUES子句
  }

  @Override
  public void bind(PreparedStatement preparedStatement) throws SQLException { // 绑定参数到PreparedStatement，按顺序填充SQL语句中的占位符
    PreparedStatementBinder binder = // 创建PreparedStatementBinder对象，用于绑定参数
        new PreparedStatementBinder(preparedStatement, tableMetadata, rdbEngine); // 初始化绑定器，传入PreparedStatement、表元数据和数据库引擎策略

    // For the USING SELECT statement // 为USING SELECT语句绑定参数
    for (Column<?> column : partitionKey.getColumns()) { // 遍历分区键的所有列
      column.accept(binder); // 使用访问者模式，将列值绑定到PreparedStatement
      binder.throwSQLExceptionIfOccurred(); // 如果绑定过程中发生SQL异常，立即抛出
    }
    if (clusteringKey.isPresent()) { // 如果存在聚集键
      for (Column<?> column : clusteringKey.get().getColumns()) { // 遍历聚集键的所有列
        column.accept(binder); // 使用访问者模式，将列值绑定到PreparedStatement
        binder.throwSQLExceptionIfOccurred(); // 如果绑定过程中发生SQL异常，立即抛出
      }
    }

    // For the UPDATE statement // 为UPDATE语句绑定参数
    for (Column<?> column : columns.values()) { // 遍历所有要更新的列
      column.accept(binder); // 使用访问者模式，将列值绑定到PreparedStatement
      binder.throwSQLExceptionIfOccurred(); // 如果绑定过程中发生SQL异常，立即抛出
    }

    // For the INSERT statement // 为INSERT语句绑定参数
    for (Column<?> column : partitionKey.getColumns()) { // 遍历分区键的所有列
      column.accept(binder); // 使用访问者模式，将列值绑定到PreparedStatement
      binder.throwSQLExceptionIfOccurred(); // 如果绑定过程中发生SQL异常，立即抛出
    }
    if (clusteringKey.isPresent()) { // 如果存在聚集键
      for (Column<?> column : clusteringKey.get().getColumns()) { // 遍历聚集键的所有列
        column.accept(binder); // 使用访问者模式，将列值绑定到PreparedStatement
        binder.throwSQLExceptionIfOccurred(); // 如果绑定过程中发生SQL异常，立即抛出
      }
    }
    for (Column<?> column : columns.values()) { // 遍历所有要插入的列
      column.accept(binder); // 使用访问者模式，将列值绑定到PreparedStatement
      binder.throwSQLExceptionIfOccurred(); // 如果绑定过程中发生SQL异常，立即抛出
    }
  }
}
