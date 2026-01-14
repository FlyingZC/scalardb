package com.scalar.db.storage.jdbc.query;

import static com.scalar.db.storage.jdbc.query.QueryUtils.getConditionString;

import com.scalar.db.api.ConditionalExpression;
import com.scalar.db.api.ConditionalExpression.Operator;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.Column;
import com.scalar.db.io.Key;
import com.scalar.db.storage.jdbc.RdbEngineStrategy;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class UpdateQuery implements Query { // 封装UPDATE SQL语句的查询类，负责构建和绑定UPDATE操作的SQL语句，支持多条件更新，线程安全

  private final RdbEngineStrategy rdbEngine; // 关系数据库引擎策略，用于处理不同数据库的SQL语法差异（如表名、字段名引号、条件表达式等）
  private final String schema; // 数据库模式名称（schema），用于限定表名的命名空间
  private final String table; // 表名，指定要更新的目标表
  private final TableMetadata tableMetadata; // 表元数据，包含表的列信息、数据类型等，用于参数绑定时的类型检查
  private final Key partitionKey; // 分区键，用于WHERE条件中定位要更新的记录，是UPDATE操作的主要定位条件
  private final Optional<Key> clusteringKey; // 聚集键（可选），用于WHERE条件中进一步精确定位记录，与分区键共同构成主键
  private final Map<String, Column<?>> columns; // 要更新的列及其新值的映射，键为列名，值为列对象，对应SET子句
  private final List<ConditionalExpression> otherConditions; // 其他条件表达式列表，用于WHERE条件中的额外过滤条件（如大于、小于等）

  private UpdateQuery(Builder builder) { // 私有构造函数，通过Builder模式创建UpdateQuery实例，确保对象构建的完整性和不可变性
    rdbEngine = builder.rdbEngine; // 从Builder中获取关系数据库引擎策略
    schema = builder.schema; // 从Builder中获取数据库模式名称
    table = builder.table; // 从Builder中获取表名
    tableMetadata = builder.tableMetadata; // 从Builder中获取表元数据
    partitionKey = builder.partitionKey; // 从Builder中获取分区键
    clusteringKey = builder.clusteringKey; // 从Builder中获取聚集键
    columns = builder.columns; // 从Builder中获取要更新的列映射
    otherConditions = builder.otherConditions; // 从Builder中获取其他条件表达式
  }

  @Override
  public String sql() { // 生成完整的UPDATE SQL语句字符串，包含UPDATE、SET和WHERE子句
    return "UPDATE " // UPDATE关键字，标识这是一个更新操作
        + rdbEngine.encloseFullTableName(schema, table) // 使用数据库引擎策略封装完整的表名（包含schema，处理引号和特殊字符）
        + " SET " // SET关键字，标识后面跟随要更新的列赋值
        + makeSetSqlString() // 生成SET子句的SQL字符串，包含所有要更新的列及其参数占位符
        + " WHERE " // WHERE关键字，标识后面跟随更新条件
        + makeConditionSqlString(); // 生成WHERE条件子句的SQL字符串，包含分区键、聚集键和其他条件
  }

  private String makeSetSqlString() { // 生成SET子句的SQL字符串，将所有要更新的列转换为"列名=?"的格式并用逗号连接
    return columns.keySet().stream() // 获取所有要更新的列名的流
        .map(n -> rdbEngine.enclose(n) + "=?") // 将每个列名用数据库引擎策略封装（处理引号），并添加"=?"参数占位符
        .collect(Collectors.joining(",")); // 将所有"列名=?"片段用逗号连接成一个完整的SET子句字符串
  }

  private String makeConditionSqlString() { // 生成WHERE条件子句的SQL字符串，包含分区键、聚集键和其他条件的参数化SQL
    List<String> conditions = new ArrayList<>(); // 创建条件列表，用于存储所有条件片段
    partitionKey.getColumns().forEach(v -> conditions.add(rdbEngine.enclose(v.getName()) + "=?")); // 遍历分区键的所有列，将每个列名封装后添加"=?"条件到列表
    clusteringKey.ifPresent( // 如果存在聚集键
        k -> k.getColumns().forEach(v -> conditions.add(rdbEngine.enclose(v.getName()) + "=?"))); // 遍历聚集键的所有列，将每个列名封装后添加"=?"条件到列表
    otherConditions.forEach( // 遍历其他条件表达式
        c ->
            conditions.add( // 将每个条件表达式转换为SQL字符串并添加到条件列表
                getConditionString(c.getColumn().getName(), c.getOperator(), rdbEngine))); // 使用QueryUtils工具方法生成条件字符串（如"列名 > ?"）
    return String.join(" AND ", conditions); // 将所有条件片段用" AND "连接成一个完整的WHERE条件子句
  }

  @Override
  public void bind(PreparedStatement preparedStatement) throws SQLException { // 将参数值绑定到PreparedStatement的占位符上，按SET子句、WHERE条件的顺序依次绑定
    PreparedStatementBinder binder = // 创建PreparedStatementBinder对象，用于处理参数绑定的类型转换和异常检查
        new PreparedStatementBinder(preparedStatement, tableMetadata, rdbEngine); // 使用PreparedStatement、表元数据和数据库引擎策略初始化绑定器

    for (Column<?> column : columns.values()) { // 遍历所有要更新的列（对应SET子句的参数）
      column.accept(binder); // 使用访问者模式，让列对象将自己绑定到PreparedStatement上
      binder.throwSQLExceptionIfOccurred(); // 检查绑定过程中是否发生SQL异常，如果有则抛出
    }

    for (Column<?> column : partitionKey.getColumns()) { // 遍历分区键的所有列（对应WHERE条件中的分区键参数）
      column.accept(binder); // 使用访问者模式，将分区键列绑定到PreparedStatement上
      binder.throwSQLExceptionIfOccurred(); // 检查绑定过程中是否发生SQL异常，如果有则抛出
    }

    if (clusteringKey.isPresent()) { // 如果存在聚集键
      for (Column<?> column : clusteringKey.get().getColumns()) { // 遍历聚集键的所有列（对应WHERE条件中的聚集键参数）
        column.accept(binder); // 使用访问者模式，将聚集键列绑定到PreparedStatement上
        binder.throwSQLExceptionIfOccurred(); // 检查绑定过程中是否发生SQL异常，如果有则抛出
      }
    }

    for (ConditionalExpression condition : otherConditions) { // 遍历其他条件表达式（对应WHERE条件中的额外条件参数）
      // no need to bind for 'is null' and 'is not null' conditions // IS_NULL和IS_NOT_NULL条件不需要绑定参数值，因为它们是固定值
      if (condition.getOperator() != Operator.IS_NULL // 如果条件操作符不是IS_NULL
          && condition.getOperator() != Operator.IS_NOT_NULL) { // 且条件操作符不是IS_NOT_NULL
        condition.getColumn().accept(binder); // 使用访问者模式，将条件表达式的列值绑定到PreparedStatement上
        binder.throwSQLExceptionIfOccurred(); // 检查绑定过程中是否发生SQL异常，如果有则抛出
      }
    }
  }

  public static class Builder { // UpdateQuery的构建器类，采用Builder模式实现链式调用，用于构建UpdateQuery实例
    private final RdbEngineStrategy rdbEngine; // 关系数据库引擎策略，必填字段
    private final String schema; // 数据库模式名称，必填字段
    private final String table; // 表名，必填字段
    private final TableMetadata tableMetadata; // 表元数据，必填字段
    List<ConditionalExpression> otherConditions; // 其他条件表达式列表，可选字段
    private Key partitionKey; // 分区键，可选字段
    private Optional<Key> clusteringKey; // 聚集键，可选字段
    private Map<String, Column<?>> columns; // 要更新的列映射，可选字段

    Builder(RdbEngineStrategy rdbEngine, String schema, String table, TableMetadata tableMetadata) { // Builder构造函数，初始化必填字段
      this.rdbEngine = rdbEngine; // 设置关系数据库引擎策略
      this.schema = schema; // 设置数据库模式名称
      this.table = table; // 设置表名
      this.tableMetadata = tableMetadata; // 设置表元数据
    }

    @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：允许直接暴露可变的外部引用，因为UpdateQuery是不可变的
    public Builder set(Map<String, Column<?>> columns) { // 设置要更新的列映射，返回Builder实例以支持链式调用
      this.columns = columns; // 保存要更新的列映射
      return this; // 返回Builder实例，支持链式调用
    }

    public Builder where(Key partitionKey, Optional<Key> clusteringKey) { // 设置WHERE条件（仅包含分区键和聚集键），返回Builder实例以支持链式调用
      return where(partitionKey, clusteringKey, Collections.emptyList()); // 调用重载的where方法，其他条件列表为空
    }

    @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：允许直接暴露可变的外部引用，因为UpdateQuery是不可变的
    public Builder where( // 设置WHERE条件（包含分区键、聚集键和其他条件），返回Builder实例以支持链式调用
        Key partitionKey, // 分区键参数
        Optional<Key> clusteringKey, // 聚集键参数
        List<ConditionalExpression> otherConditions) { // 其他条件表达式列表参数
      this.partitionKey = partitionKey; // 保存分区键
      this.clusteringKey = clusteringKey; // 保存聚集键
      this.otherConditions = otherConditions; // 保存其他条件表达式列表
      return this; // 返回Builder实例，支持链式调用
    }

    public UpdateQuery build() { // 构建UpdateQuery实例，完成Builder模式构建流程
      return new UpdateQuery(this); // 使用当前Builder实例创建并返回UpdateQuery对象
    }
  }
}
