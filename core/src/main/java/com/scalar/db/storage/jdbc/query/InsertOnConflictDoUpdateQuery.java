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

@ThreadSafe // 线程安全注解，表示该类是线程安全的
public class InsertOnConflictDoUpdateQuery implements UpsertQuery { // 实现UpsertQuery接口的INSERT ON CONFLICT DO UPDATE查询类，用于支持PostgreSQL风格的upsert操作

  private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略对象，用于处理不同数据库的SQL语法差异（如标识符引用、数据类型转换等）
  private final String schema; // 数据库schema名称，用于限定表的命名空间
  private final String table; // 表名称
  private final TableMetadata tableMetadata; // 表元数据对象，包含表的列定义、数据类型等信息
  private final Key partitionKey; // 分区键对象，用于标识记录的分区
  private final Optional<Key> clusteringKey; // 聚簇键的Optional包装对象，用于标识记录在分区内的排序位置，可能为空
  private final Map<String, Column<?>> columns; // 列名到列对象的映射，包含需要插入或更新的非键列

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告EI_EXPOSE_REP2，表示有意将可变内部状态暴露给外部调用者
  public InsertOnConflictDoUpdateQuery(Builder builder) { // 构造函数，接收Builder对象初始化查询参数
    rdbEngine = builder.rdbEngine; // 从builder中获取关系型数据库引擎策略
    schema = builder.schema; // 从builder中获取schema名称
    table = builder.table; // 从builder中获取表名称
    tableMetadata = builder.tableMetadata; // 从builder中获取表元数据
    partitionKey = builder.partitionKey; // 从builder中获取分区键
    clusteringKey = builder.clusteringKey; // 从builder中获取聚簇键
    columns = builder.columns; // 从builder中获取列映射
  }

  @Override
  public String sql() { // 生成完整的INSERT ON CONFLICT DO UPDATE SQL语句
    return "INSERT INTO " // SQL的INSERT INTO关键字开始
        + rdbEngine.encloseFullTableName(schema, table) // 使用数据库引擎策略封装完整的表名（包括schema和表名，处理标识符引用）
        + " " // 空格分隔
        + makeValuesSqlString() // 生成VALUES子句部分
        + " " // 空格分隔
        + makeOnConflictDoUpdateSqlString(); // 生成ON CONFLICT DO UPDATE子句部分
  }

  private String makeValuesSqlString() { // 生成VALUES子句的SQL字符串部分
    List<String> names = new ArrayList<>(); // 创建列名列表，用于存储所有需要插入的列名
    partitionKey.getColumns().forEach(v -> names.add(v.getName())); // 将分区键的所有列名添加到列表中
    clusteringKey.ifPresent(k -> k.getColumns().forEach(v -> names.add(v.getName()))); // 如果聚簇键存在，将其所有列名添加到列表中
    names.addAll(columns.keySet()); // 将所有非键列的列名添加到列表中

    return "(" // 返回左括号，开始列名列表
        + names.stream().map(rdbEngine::enclose).collect(Collectors.joining(",")) // 使用数据库引擎策略封装每个列名并用逗号连接
        + ") VALUES (" // 右括号结束列名列表，紧接着VALUES关键字和左括号开始值列表
        + names.stream().map(n -> "?").collect(Collectors.joining(",")) // 为每个列生成一个问号占位符并用逗号连接，用于PreparedStatement参数绑定
        + ")"; // 右括号结束值列表
  }

  private String makeOnConflictDoUpdateSqlString() { // 生成ON CONFLICT DO UPDATE子句的SQL字符串部分
    List<String> primaryKeys = new ArrayList<>(); // 创建主键列表，用于存储所有主键列名
    partitionKey.getColumns().forEach(v -> primaryKeys.add(v.getName())); // 将分区键的所有列名作为主键添加到列表中
    clusteringKey.ifPresent(k -> k.getColumns().forEach(v -> primaryKeys.add(v.getName()))); // 如果聚簇键存在，将其所有列名作为主键添加到列表中

    StringBuilder sql = new StringBuilder(); // 创建SQL字符串构建器
    sql.append("ON CONFLICT (") // 追加ON CONFLICT关键字和左括号，开始冲突检测列列表
        .append(primaryKeys.stream().map(rdbEngine::enclose).collect(Collectors.joining(","))) // 使用数据库引擎策略封装每个主键列名并用逗号连接
        .append(") DO "); // 右括号结束冲突检测列列表，追加DO关键字
    if (!columns.isEmpty()) { // 如果存在需要更新的非键列
      sql.append("UPDATE SET ") // 追加UPDATE SET关键字
          .append( // 追加更新赋值表达式列表
              columns.keySet().stream() // 获取所有非键列的列名流
                  .map(n -> rdbEngine.enclose(n) + "=?") // 将每个列名封装并加上等号和问号占位符
                  .collect(Collectors.joining(","))); // 用逗号连接所有更新赋值表达式
    } else { // 如果不存在需要更新的非键列
      sql.append("NOTHING"); // 追加NOTHING关键字，表示冲突时不执行任何操作
    }
    return sql.toString(); // 返回构建好的ON CONFLICT DO UPDATE子句字符串
  }

  @Override
  public void bind(PreparedStatement preparedStatement) throws SQLException { // 绑定参数到PreparedStatement，为所有占位符设置实际值
    PreparedStatementBinder binder = // 创建PreparedStatementBinder对象，用于将Column值绑定到PreparedStatement
        new PreparedStatementBinder(preparedStatement, tableMetadata, rdbEngine); // 传入PreparedStatement、表元数据和数据库引擎策略

    for (Column<?> column : partitionKey.getColumns()) { // 遍历分区键的所有列
      column.accept(binder); // 使用访问者模式将列值绑定到PreparedStatement
      binder.throwSQLExceptionIfOccurred(); // 检查是否发生SQL异常，如果有则抛出
    }

    if (clusteringKey.isPresent()) { // 如果聚簇键存在
      for (Column<?> column : clusteringKey.get().getColumns()) { // 遍历聚簇键的所有列
        column.accept(binder); // 使用访问者模式将列值绑定到PreparedStatement
        binder.throwSQLExceptionIfOccurred(); // 检查是否发生SQL异常，如果有则抛出
      }
    }

    for (Column<?> column : columns.values()) { // 遍历所有非键列
      column.accept(binder); // 使用访问者模式将列值绑定到PreparedStatement（用于INSERT的VALUES部分）
      binder.throwSQLExceptionIfOccurred(); // 检查是否发生SQL异常，如果有则抛出
    }

    // For ON DUPLICATE KEY UPDATE // 为ON CONFLICT DO UPDATE部分绑定参数（需要再次绑定非键列的值）
    for (Column<?> column : columns.values()) { // 再次遍历所有非键列
      column.accept(binder); // 使用访问者模式将列值绑定到PreparedStatement（用于UPDATE SET部分）
      binder.throwSQLExceptionIfOccurred(); // 检查是否发生SQL异常，如果有则抛出
    }
  }
}
