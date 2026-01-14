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
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class InsertQuery implements Query { // JDBC插入查询类，用于生成INSERT SQL语句并绑定参数到PreparedStatement，支持多种关系型数据库引擎，线程安全设计

  private final RdbEngineStrategy rdbEngine; // 关系型数据库策略对象，用于处理不同数据库的SQL语法差异（如标识符引号、数据类型转换等）
  private final String schema; // 数据库模式名（schema），用于限定表名的命名空间
  private final String table; // 目标表名，用于构建INSERT语句
  private final TableMetadata tableMetadata; // 表元数据对象，包含表的列定义、数据类型等结构信息，用于参数绑定时的类型检查
  private final Key partitionKey; // 分区键，用于标识数据在数据库中的物理分区位置，是INSERT语句中的主键组成部分
  private final Optional<Key> clusteringKey; // 聚类键（可选），用于在分区内部进行数据排序和范围查询，是复合主键的辅助部分
  private final Map<String, Column<?>> columns; // 非键列的列名到列对象的映射，包含需要插入的其他业务数据列

  private InsertQuery(Builder builder) { // 私有构造函数，通过Builder模式创建InsertQuery实例，确保对象创建的完整性和不可变性
    rdbEngine = builder.rdbEngine; // 从Builder中获取数据库策略对象
    schema = builder.schema; // 从Builder中获取模式名
    table = builder.table; // 从Builder中获取表名
    tableMetadata = builder.tableMetadata; // 从Builder中获取表元数据
    partitionKey = builder.partitionKey; // 从Builder中获取分区键
    clusteringKey = builder.clusteringKey; // 从Builder中获取聚类键
    columns = builder.columns; // 从Builder中获取列数据映射
  }

  @Override
  public String sql() { // 生成完整的INSERT SQL语句，包含表名和列定义部分
    return "INSERT INTO " // SQL INSERT语句的起始关键字
        + rdbEngine.encloseFullTableName(schema, table) // 使用数据库策略封装完整的表名（schema.table），处理不同数据库的标识符引用规则
        + " " // 分隔符，用于分隔表名和列定义部分
        + makeValuesSqlString(); // 生成列名列表和占位符部分的SQL字符串（如(col1,col2) VALUES (?,?)）
  }

  private String makeValuesSqlString() { // 生成INSERT语句中的列名列表和参数占位符部分
    List<String> names = new ArrayList<>(); // 创建列名列表，用于存储所有需要插入的列名（包括分区键、聚类键和普通列）
    partitionKey.getColumns().forEach(v -> names.add(v.getName())); // 将分区键的所有列名添加到列表中
    clusteringKey.ifPresent(k -> k.getColumns().forEach(v -> names.add(v.getName()))); // 如果存在聚类键，将其所有列名添加到列表中
    names.addAll(columns.keySet()); // 将所有非键列的列名添加到列表中
    return "(" // 返回列名列表的左括号
        + names.stream().map(rdbEngine::enclose).collect(Collectors.joining(",")) // 使用数据库策略封装每个列名，并用逗号连接成字符串
        + ") VALUES (" // 列名列表的右括号和VALUES关键字的左括号
        + names.stream().map(n -> "?").collect(Collectors.joining(",")) // 为每个列生成一个问号占位符，并用逗号连接成字符串
        + ")"; // VALUES关键字的右括号，完成SQL字符串的构建
  }

  @Override
  public void bind(PreparedStatement preparedStatement) throws SQLException { // 将列数据绑定到PreparedStatement的参数位置，按分区键、聚类键、普通列的顺序依次绑定
    PreparedStatementBinder binder = // 创建PreparedStatement绑定器对象，用于处理不同数据类型到JDBC参数的转换
        new PreparedStatementBinder(preparedStatement, tableMetadata, rdbEngine); // 绑定器需要PreparedStatement对象、表元数据和数据库策略

    for (Column<?> column : partitionKey.getColumns()) { // 遍历分区键的所有列
      column.accept(binder); // 使用访问者模式，让列对象自己调用绑定器的相应方法进行参数绑定
      binder.throwSQLExceptionIfOccurred(); // 检查绑定过程中是否发生SQL异常，如有则立即抛出
    }

    if (clusteringKey.isPresent()) { // 检查是否存在聚类键
      for (Column<?> column : clusteringKey.get().getColumns()) { // 遍历聚类键的所有列
        column.accept(binder); // 使用访问者模式进行参数绑定
        binder.throwSQLExceptionIfOccurred(); // 检查并抛出可能的SQL异常
      }
    }

    for (Column<?> column : columns.values()) { // 遍历所有非键列的列对象
      column.accept(binder); // 使用访问者模式进行参数绑定
      binder.throwSQLExceptionIfOccurred(); // 检查并抛出可能的SQL异常
    }
  }

  public static class Builder { // InsertQuery的静态内部Builder类，采用建造者模式实现复杂对象的构造，支持链式调用
    private final RdbEngineStrategy rdbEngine; // 关系型数据库策略对象，必需参数
    private final String schema; // 数据库模式名，必需参数
    private final String table; // 目标表名，必需参数
    private final TableMetadata tableMetadata; // 表元数据对象，必需参数
    private Key partitionKey; // 分区键，可选参数，使用values方法设置
    private Optional<Key> clusteringKey; // 聚类键，可选参数，使用values方法设置
    private Map<String, Column<?>> columns; // 非键列映射，可选参数，使用values方法设置

    Builder(RdbEngineStrategy rdbEngine, String schema, String table, TableMetadata tableMetadata) { // Builder构造函数，接收所有必需参数
      this.rdbEngine = rdbEngine; // 初始化数据库策略对象
      this.schema = schema; // 初始化模式名
      this.table = table; // 初始化表名
      this.tableMetadata = tableMetadata; // 初始化表元数据
    }

    @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：允许暴露可变对象引用（外部Map），因为这是有意设计的，调用方负责保证数据安全
    public Builder values( // 设置插入操作的所有值，包括分区键、聚类键和普通列
        Key partitionKey, Optional<Key> clusteringKey, Map<String, Column<?>> columns) { // 接收分区键、可选的聚类键和列映射
      this.partitionKey = partitionKey; // 保存分区键
      this.clusteringKey = clusteringKey; // 保存聚类键
      this.columns = columns; // 保存列映射
      return this; // 返回Builder实例，支持链式调用
    }

    public InsertQuery build() { // 构建并返回InsertQuery实例
      return new InsertQuery(this); // 调用InsertQuery的私有构造函数创建实例
    }
  }
}
