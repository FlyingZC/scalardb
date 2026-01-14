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
import java.util.Optional;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe // 标记该类为线程安全的，可以在多线程环境下安全使用
public class DeleteQuery implements Query { // JDBC删除查询实现类，用于构建和执行数据库的DELETE操作，实现了Query接口

  private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略，用于处理不同数据库的方言差异（如MySQL、PostgreSQL等的语法差异）
  private final String schema; // 数据库schema名称，用于限定表的作用域
  private final String table; // 目标表名，指定要删除数据的表
  private final TableMetadata tableMetadata; // 表元数据信息，包含表的列定义、数据类型等元信息，用于类型检查和参数绑定
  private final Key partitionKey; // 分区键，用于标识数据的分区，是删除操作的主键条件之一
  private final Optional<Key> clusteringKey; // 聚簇键（可选），用于在分区内进一步定位数据，是删除操作的辅助键条件
  private final List<ConditionalExpression> otherConditions; // 其他条件表达式列表，用于构建额外的WHERE条件（如条件删除）

  private DeleteQuery(Builder builder) { // 私有构造函数，通过Builder模式创建实例，确保对象创建的完整性和不可变性
    rdbEngine = builder.rdbEngine; // 从构建器中获取数据库引擎策略
    schema = builder.schema; // 从构建器中获取schema名称
    table = builder.table; // 从构建器中获取表名
    tableMetadata = builder.tableMetadata; // 从构建器中获取表元数据
    partitionKey = builder.partitionKey; // 从构建器中获取分区键
    clusteringKey = builder.clusteringKey; // 从构建器中获取聚簇键
    otherConditions = builder.otherConditions; // 从构建器中获取其他条件表达式
  }

  @Override
  public String sql() { // 生成DELETE SQL语句的方法，返回完整的SQL字符串
    return "DELETE FROM " // DELETE操作的基础SQL语句开始部分
        + rdbEngine.encloseFullTableName(schema, table) // 根据数据库方言封装完整的表名（包括schema，处理特殊字符和大小写）
        + " WHERE " // WHERE子句开始，用于指定删除条件
        + conditionSqlString(); // 调用方法生成条件SQL字符串，包含分区键、聚簇键和其他条件
  }

  private String conditionSqlString() { // 生成WHERE条件SQL字符串的私有方法，将所有条件组合成AND连接的SQL表达式
    List<String> conditions = new ArrayList<>(); // 创建条件列表，用于存储各个条件的SQL字符串
    partitionKey.getColumns().forEach(v -> conditions.add(rdbEngine.enclose(v.getName()) + "=?")); // 遍历分区键的所有列，为每列生成"列名=?"的参数化条件，并添加到条件列表
    clusteringKey.ifPresent( // 如果存在聚簇键
        k -> k.getColumns().forEach(v -> conditions.add(rdbEngine.enclose(v.getName()) + "=?"))); // 遍历聚簇键的所有列，为每列生成"列名=?"的参数化条件，并添加到条件列表
    otherConditions.forEach( // 遍历其他条件表达式
        c -> // 对每个条件表达式
            conditions.add( // 将生成的条件SQL添加到条件列表
                getConditionString(c.getColumn().getName(), c.getOperator(), rdbEngine))); // 调用工具方法根据列名、操作符和数据库引擎生成条件SQL字符串
    return String.join(" AND ", conditions); // 将所有条件用" AND "连接成完整的WHERE条件字符串
  }

  @Override
  public void bind(PreparedStatement preparedStatement) throws SQLException { // 绑定参数到PreparedStatement的方法，将值设置到SQL的占位符中
    PreparedStatementBinder binder = // 创建PreparedStatement绑定器实例，用于处理不同数据类型的参数绑定
        new PreparedStatementBinder(preparedStatement, tableMetadata, rdbEngine); // 初始化绑定器，传入PreparedStatement、表元数据和数据库引擎策略

    for (Column<?> column : partitionKey.getColumns()) { // 遍历分区键的所有列
      column.accept(binder); // 使用访问者模式，让列对象接受绑定器的访问，根据列类型绑定对应的参数值
      binder.throwSQLExceptionIfOccurred(); // 检查绑定过程中是否发生SQL异常，如有则抛出
    }

    if (clusteringKey.isPresent()) { // 如果存在聚簇键
      for (Column<?> column : clusteringKey.get().getColumns()) { // 遍历聚簇键的所有列
        column.accept(binder); // 使用访问者模式，让列对象接受绑定器的访问，根据列类型绑定对应的参数值
        binder.throwSQLExceptionIfOccurred(); // 检查绑定过程中是否发生SQL异常，如有则抛出
      }
    }

    for (ConditionalExpression condition : otherConditions) { // 遍历其他条件表达式
      // no need to bind for 'is null' and 'is not null' conditions // 对于IS_NULL和IS_NOT_NULL操作符不需要绑定参数值
      if (condition.getOperator() != Operator.IS_NULL // 如果操作符不是IS_NULL
          && condition.getOperator() != Operator.IS_NOT_NULL) { // 且操作符不是IS_NOT_NULL
        condition.getColumn().accept(binder); // 绑定条件表达式的列值到PreparedStatement
        binder.throwSQLExceptionIfOccurred(); // 检查绑定过程中是否发生SQL异常，如有则抛出
      }
    }
  }

  public static class Builder { // 静态内部Builder类，用于构建DeleteQuery实例，采用Builder模式支持链式调用
    private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略，不可变字段
    private final String schema; // 数据库schema名称，不可变字段
    private final String table; // 目标表名，不可变字段
    private final TableMetadata tableMetadata; // 表元数据信息，不可变字段
    private Key partitionKey; // 分区键，可变字段，通过where方法设置
    private Optional<Key> clusteringKey; // 聚簇键，可变字段，通过where方法设置
    private List<ConditionalExpression> otherConditions; // 其他条件表达式列表，可变字段，通过where方法设置

    Builder(RdbEngineStrategy rdbEngine, String schema, String table, TableMetadata tableMetadata) { // Builder构造函数，初始化必需的不可变字段
      this.rdbEngine = rdbEngine; // 保存数据库引擎策略
      this.schema = schema; // 保存schema名称
      this.table = table; // 保存表名
      this.tableMetadata = tableMetadata; // 保存表元数据
    }

    public Builder where(Key partitionKey, Optional<Key> clusteringKey) { // 设置WHERE条件的简便方法，仅设置分区键和聚簇键
      return where(partitionKey, clusteringKey, Collections.emptyList()); // 调用完整的where方法，传入空列表作为其他条件
    }

    @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告，允许暴露可变的外部引用（otherConditions列表）
    public Builder where( // 设置完整的WHERE条件，包括分区键、聚簇键和其他条件表达式
        Key partitionKey, // 分区键参数
        Optional<Key> clusteringKey, // 聚簇键参数（可选）
        List<ConditionalExpression> otherConditions) { // 其他条件表达式列表参数
      this.partitionKey = partitionKey; // 保存分区键
      this.clusteringKey = clusteringKey; // 保存聚簇键
      this.otherConditions = otherConditions; // 保存其他条件表达式列表
      return this; // 返回Builder实例，支持链式调用
    }

    public DeleteQuery build() { // 构建DeleteQuery实例的方法
      return new DeleteQuery(this); // 创建并返回DeleteQuery实例，传入当前Builder对象
    }
  }
}