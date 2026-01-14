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

@ThreadSafe // 标记该类为线程安全的，可以在多线程环境下安全使用
public class InsertOnDuplicateKeyUpdateQuery implements UpsertQuery { // 实现UpsertQuery接口，提供基于MySQL的INSERT ... ON DUPLICATE KEY UPDATE语法的upsert操作实现

  private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略对象，用于处理不同数据库的SQL语法差异（如表名、列名的引号处理等）
  private final String schema; // 数据库schema名称（命名空间），用于定位表所在的schema
  private final String table; // 目标表名，用于指定要执行upsert操作的表
  private final TableMetadata tableMetadata; // 表元数据对象，包含表的结构信息（列名、列类型等），用于参数绑定时的类型转换
  private final Key partitionKey; // 分区键对象，用于标识记录的分区，是表的主键的一部分
  private final Optional<Key> clusteringKey; // 聚簇键的Optional包装对象，用于标识记录在分区内的排序，是表主键的另一部分（可能不存在）
  private final Map<String, Column<?>> columns; // 要更新或插入的列集合，键为列名，值为列对象，包含列名和对应的值

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：允许暴露内部的可变对象引用（这里是Map类型），因为该类是线程安全的且Map不会被修改
  public InsertOnDuplicateKeyUpdateQuery(Builder builder) { // 构造函数，通过Builder模式初始化所有必填字段
    rdbEngine = builder.rdbEngine; // 从builder中获取关系型数据库引擎策略对象
    schema = builder.schema; // 从builder中获取schema名称
    table = builder.table; // 从builder中获取表名
    tableMetadata = builder.tableMetadata; // 从builder中获取表元数据对象
    partitionKey = builder.partitionKey; // 从builder中获取分区键对象
    clusteringKey = builder.clusteringKey; // 从builder中获取聚簇键对象（可能为空）
    columns = builder.columns; // 从builder中获取要更新的列集合
  }

  @Override
  public String sql() { // 生成并返回完整的INSERT ... ON DUPLICATE KEY UPDATE SQL语句字符串
    StringBuilder sql; // 用于构建SQL语句的StringBuilder对象
    if (!columns.isEmpty()) { // 如果存在需要更新的列
      sql = new StringBuilder("INSERT INTO "); // 使用标准的INSERT INTO语法，会执行ON DUPLICATE KEY UPDATE逻辑
    } else { // 如果没有需要更新的列
      sql = new StringBuilder("INSERT IGNORE INTO "); // 使用INSERT IGNORE INTO语法，忽略重复键冲突（不执行更新）
    }
    sql.append(rdbEngine.encloseFullTableName(schema, table)) // 添加表名，使用数据库引擎策略处理schema和表名的引号包裹
        .append(" ") // 添加空格分隔符
        .append(makeValuesSqlString()); // 添加VALUES子句，包含所有列名和占位符
    if (!columns.isEmpty()) { // 如果存在需要更新的列
      sql.append(" ").append(makeOnDuplicateKeyUpdateSqlString()); // 添加ON DUPLICATE KEY UPDATE子句，指定冲突时的更新逻辑
    }
    return sql.toString(); // 返回构建完成的完整SQL语句字符串
  }

  private String makeValuesSqlString() { // 生成VALUES子句的SQL字符串，包含列名列表和对应的占位符
    List<String> names = new ArrayList<>(); // 创建列名列表，用于存储所有需要插入的列名
    partitionKey.getColumns().forEach(v -> names.add(v.getName())); // 将分区键的所有列名添加到列名列表中
    clusteringKey.ifPresent(k -> k.getColumns().forEach(v -> names.add(v.getName()))); // 如果聚簇键存在，将其所有列名添加到列名列表中
    names.addAll(columns.keySet()); // 将所有待更新列的名称添加到列名列表中
    return "(" // 返回构建好的VALUES子句字符串
        + names.stream().map(rdbEngine::enclose).collect(Collectors.joining(",")) // 列名部分：将列名列表通过数据库引擎策略处理后用逗号连接，用括号包裹
        + ") VALUES (" // VALUES关键字
        + names.stream().map(n -> "?").collect(Collectors.joining(",")) // 占位符部分：为每个列名生成一个问号占位符，用逗号连接
        + ")"; // 闭合VALUES子句的括号
  }

  private String makeOnDuplicateKeyUpdateSqlString() { // 生成ON DUPLICATE KEY UPDATE子句的SQL字符串，指定冲突时的更新逻辑
    return "ON DUPLICATE KEY UPDATE " // ON DUPLICATE KEY UPDATE关键字
        + columns.keySet().stream() // 遍历待更新列的键集合
            .map(n -> rdbEngine.enclose(n) + "=?") // 将每个列名处理后生成"列名=?"的赋值表达式
            .collect(Collectors.joining(",")); // 用逗号连接所有的赋值表达式
  }

  @Override
  public void bind(PreparedStatement preparedStatement) throws SQLException { // 将参数值绑定到PreparedStatement的占位符上，按照SQL语句中占位符的顺序依次绑定
    PreparedStatementBinder binder = // 创建PreparedStatementBinder对象，用于参数绑定的工具类
        new PreparedStatementBinder(preparedStatement, tableMetadata, rdbEngine); // 初始化binder，传入预编译语句、表元数据和数据库引擎策略

    for (Column<?> column : partitionKey.getColumns()) { // 遍历分区键的所有列
      column.accept(binder); // 使用访问者模式，让列对象接受binder访问，将列值绑定到PreparedStatement的当前占位符位置
      binder.throwSQLExceptionIfOccurred(); // 检查并抛出在绑定过程中可能发生的SQL异常
    }

    if (clusteringKey.isPresent()) { // 如果聚簇键存在
      for (Column<?> column : clusteringKey.get().getColumns()) { // 遍历聚簇键的所有列
        column.accept(binder); // 将列值绑定到PreparedStatement的当前占位符位置
        binder.throwSQLExceptionIfOccurred(); // 检查并抛出绑定过程中可能发生的SQL异常
      }
    }

    for (Column<?> column : columns.values()) { // 遍历所有待更新列的值
      column.accept(binder); // 将列值绑定到PreparedStatement的当前占位符位置（用于INSERT部分的VALUES子句）
      binder.throwSQLExceptionIfOccurred(); // 检查并抛出绑定过程中可能发生的SQL异常
    }

    // For ON DUPLICATE KEY UPDATE // 为ON DUPLICATE KEY UPDATE部分绑定参数
    for (Column<?> column : columns.values()) { // 再次遍历所有待更新列的值（因为UPDATE部分也需要相同的值）
      column.accept(binder); // 将列值绑定到PreparedStatement的当前占位符位置（用于ON DUPLICATE KEY UPDATE部分）
      binder.throwSQLExceptionIfOccurred(); // 检查并抛出绑定过程中可能发生的SQL异常
    }
  }
}