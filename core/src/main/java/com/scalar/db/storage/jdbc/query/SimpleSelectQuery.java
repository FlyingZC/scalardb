package com.scalar.db.storage.jdbc.query;

import com.scalar.db.api.ConditionalExpression;
import com.scalar.db.api.ConditionalExpression.Operator;
import com.scalar.db.api.LikeExpression;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Selection.Conjunction;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.Column;
import com.scalar.db.io.Key;
import com.scalar.db.storage.jdbc.RdbEngineStrategy;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe // 标注该类是线程安全的，可以在多线程环境下安全使用
public class SimpleSelectQuery implements SelectQuery { // 简单SELECT查询实现类，负责生成和执行基本的SQL SELECT语句，用于在JDBC存储层执行查询操作

  private final List<String> projections; // 投影列列表，指定SELECT语句中要查询的列名
  private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略，用于处理不同数据库的SQL语法差异
  private final String schema; // 数据库模式名（schema），用于限定表所在的命名空间
  private final String table; // 表名，指定要查询的目标表
  private final TableMetadata tableMetadata; // 表元数据，包含表的列定义、分区键、聚类键等信息
  private final Optional<Key> partitionKey; // 分区键，用于定位数据所在的分区，可选值
  private final Optional<Key> clusteringKey; // 聚类键，用于在分区内排序数据，可选值
  private final Optional<Key> commonClusteringKey; // 公共聚类键，用于多个查询条件共享的聚类键，可选值
  private final Optional<Column<?>> startColumn; // 范围查询的起始列，用于指定扫描范围的开始位置，可选值
  private final boolean startInclusive; // 起始列是否包含在范围内，true表示包含（>=），false表示不包含（>）
  private final Optional<Column<?>> endColumn; // 范围查询的结束列，用于指定扫描范围的结束位置，可选值
  private final boolean endInclusive; // 结束列是否包含在范围内，true表示包含（<=），false表示不包含（<）
  private final List<Scan.Ordering> orderings; // 排序规则列表，指定查询结果的排序方式
  private final boolean isRangeQuery; // 是否为范围查询，标记该查询是否涉及范围扫描
  private final Optional<String> indexedColumn; // 索引列名，如果使用索引查询则包含索引列名，否则为空
  private final boolean isConditionalQuery; // 是否为条件查询，标记该查询是否包含WHERE条件
  private final boolean isCrossPartitionQuery; // 是否为跨分区查询，标记该查询是否需要扫描多个分区
  private final Set<Conjunction> conjunctions; // 条件合取集合，包含多个AND/OR组合的查询条件

  SimpleSelectQuery(Builder builder) { // 私有构造函数，通过Builder模式创建SimpleSelectQuery实例
    projections = builder.projections; // 从builder中获取投影列列表
    rdbEngine = builder.rdbEngine; // 从builder中获取关系型数据库引擎策略
    schema = builder.schema; // 从builder中获取数据库模式名
    table = builder.table; // 从builder中获取表名
    tableMetadata = builder.tableMetadata; // 从builder中获取表元数据
    partitionKey = builder.partitionKey; // 从builder中获取分区键
    clusteringKey = builder.clusteringKey; // 从builder中获取聚类键
    commonClusteringKey = builder.commonClusteringKey; // 从builder中获取公共聚类键
    startColumn = builder.startColumn; // 从builder中获取起始列
    startInclusive = builder.startInclusive; // 从builder中获取起始包含标志
    endColumn = builder.endColumn; // 从builder中获取结束列
    endInclusive = builder.endInclusive; // 从builder中获取结束包含标志
    orderings = builder.orderings; // 从builder中获取排序规则列表
    isRangeQuery = builder.isRangeQuery; // 从builder中获取范围查询标志
    indexedColumn = builder.indexedColumn; // 从builder中获取索引列名
    isConditionalQuery = builder.isConditionalQuery; // 从builder中获取条件查询标志
    isCrossPartitionQuery = builder.isCrossPartitionQuery; // 从builder中获取跨分区查询标志
    conjunctions = builder.conjunctions; // 从builder中获取条件合取集合
  }

  @Override
  public String sql() { // 生成完整的SQL SELECT语句字符串
    StringBuilder builder = // 创建StringBuilder用于构建SQL语句
        new StringBuilder("SELECT ") // 从SELECT关键字开始
            .append(rdbEngine.getProjectionsSqlForSelectQuery(tableMetadata, projections)) // 根据数据库引擎策略和表元数据生成投影列的SQL片段
            .append(" FROM ") // 添加FROM关键字
            .append(rdbEngine.encloseFullTableName(schema, table)); // 根据数据库引擎策略封装完整的表名（包含schema）
    if (isCrossPartitionQuery) { // 如果是跨分区查询
      // for cross-partition scan // 用于跨分区扫描
      builder.append(crossPartitionConditionSqlString()); // 添加跨分区查询的WHERE条件SQL片段
      builder.append(crossPartitionOrderBySqlString()); // 添加跨分区查询的ORDER BY排序SQL片段
    } else { // 如果不是跨分区查询
      // for multi-dimensional map scan // 用于多维映射扫描
      if (isConditionalQuery) { // 如果是条件查询
        builder.append(" WHERE "); // 添加WHERE关键字
        builder.append(conditionSqlString()); // 添加查询条件SQL片段
      }
      builder.append(orderBySqlString()); // 添加ORDER BY排序SQL片段
    }

    return builder.toString(); // 返回构建完成的完整SQL语句字符串
  }

  private String conditionSqlString() { // 生成查询条件的SQL字符串
    List<String> conditions = new ArrayList<>(); // 创建条件列表用于存储各个条件表达式
    partitionKey.ifPresent( // 如果存在分区键
        k -> k.getColumns().forEach(v -> conditions.add(rdbEngine.enclose(v.getName()) + "=?"))); // 遍历分区键的所有列，生成"列名=?"的条件表达式并添加到条件列表
    clusteringKey.ifPresent( // 如果存在聚类键
        k -> k.getColumns().forEach(v -> conditions.add(rdbEngine.enclose(v.getName()) + "=?"))); // 遍历聚类键的所有列，生成"列名=?"的条件表达式并添加到条件列表
    commonClusteringKey.ifPresent( // 如果存在公共聚类键
        k -> k.getColumns().forEach(v -> conditions.add(rdbEngine.enclose(v.getName()) + "=?"))); // 遍历公共聚类键的所有列，生成"列名=?"的条件表达式并添加到条件列表
    startColumn.ifPresent( // 如果存在起始列
        c -> conditions.add(rdbEngine.enclose(c.getName()) + (startInclusive ? ">=?" : ">?"))); // 根据起始包含标志生成"列名>=?"或"列名>?"的条件表达式并添加到条件列表
    endColumn.ifPresent( // 如果存在结束列
        c -> conditions.add(rdbEngine.enclose(c.getName()) + (endInclusive ? "<=?" : "<?"))); // 根据结束包含标志生成"列名<=?"或"列名<?"的条件表达式并添加到条件列表

    if (conjunctions.isEmpty()) { // 如果条件合取集合为空
      return String.join(" AND ", conditions); // 将所有条件用AND连接并返回
    } else { // 如果条件合取集合不为空
      return "(" // 返回括号包裹的键值条件
          + String.join(" AND ", conditions) // 用AND连接所有键值条件
          + ") AND (" // 添加AND连接符和左括号
          + String.join(" OR ", conjunctionSqlStrings()) // 用OR连接所有合取条件
          + ")"; // 添加右括号
    }
  }

  private String crossPartitionConditionSqlString() { // 生成跨分区查询条件的SQL字符串
    if (conjunctions.isEmpty()) { // 如果条件合取集合为空
      return ""; // 返回空字符串，不添加WHERE条件
    }

    return " WHERE " + String.join(" OR ", conjunctionSqlStrings()); // 返回WHERE关键字和用OR连接的所有合取条件
  }

  private List<String> conjunctionSqlStrings() { // 将条件合取集合转换为SQL条件字符串列表
    return conjunctions.stream() // 将条件合取集合转换为流
        .map( // 对每个合取条件进行映射
            conjunction -> // 获取单个合取条件
                conjunction.getConditions().stream() // 获取该合取条件中的所有条件表达式
                    .map( // 对每个条件表达式进行映射
                        condition -> // 获取单个条件表达式
                            rdbEngine.enclose(condition.getColumn().getName()) + convert(condition)) // 封装列名并转换为操作符SQL片段
                    .collect(Collectors.joining(" AND "))) // 用AND连接该合取条件中的所有条件表达式
        .collect(Collectors.toList()); // 收集所有合取条件的SQL字符串到列表中
  }

  private String convert(ConditionalExpression condition) { // 将条件表达式转换为SQL操作符字符串
    switch (condition.getOperator()) { // 根据操作符类型进行转换
      case EQ: // 等于操作符
        return "=?"; // 返回"=?"占位符
      case NE: // 不等于操作符
        return "!=?"; // 返回"!=?"占位符
      case GT: // 大于操作符
        return ">?"; // 返回">?"占位符
      case GTE: // 大于等于操作符
        return ">=?"; // 返回">=?"占位符
      case LT: // 小于操作符
        return "<?"; // 返回"<?"占位符
      case LTE: // 小于等于操作符
        return "<=?"; // 返回"<=?"占位符
      case IS_NULL: // 判断为空操作符
        return " IS NULL"; // 返回" IS NULL"（不需要占位符）
      case IS_NOT_NULL: // 判断非空操作符
        return " IS NOT NULL"; // 返回" IS NOT NULL"（不需要占位符）
      case LIKE: // LIKE操作符
      case NOT_LIKE: // NOT LIKE操作符
        return convert((LikeExpression) condition); // 转换为LIKE表达式SQL片段
      default: // 未知操作符
        throw new AssertionError("Unknown operator: " + condition.getOperator()); // 抛出断言错误，表示遇到了未知的操作符
    }
  }

  private String convert(LikeExpression condition) { // 将LIKE表达式转换为SQL字符串
    StringBuilder builder = // 创建StringBuilder用于构建LIKE表达式SQL
        new StringBuilder( // 根据操作符类型选择LIKE或NOT LIKE
            condition.getOperator().equals(Operator.LIKE) ? " LIKE ?" : " NOT LIKE ?");
    if (rdbEngine.getEscape(condition) != null) { // 如果数据库引擎需要转义字符
      builder.append(" ESCAPE ?"); // 添加ESCAPE子句用于指定转义字符占位符
    }
    return builder.toString(); // 返回LIKE表达式SQL字符串
  }

  private String orderBySqlString() { // 生成ORDER BY排序SQL字符串
    if (!isRangeQuery // 如果不是范围查询
        || indexedColumn.isPresent() // 或者使用了索引列
        || tableMetadata.getClusteringKeyNames().isEmpty()) { // 或者表中没有聚类键
      return ""; // 返回空字符串，不添加ORDER BY子句
    }

    List<Scan.Ordering> orderingList = new ArrayList<>(orderings); // 创建排序规则列表的副本

    Boolean reverse = null; // 初始化反转标志，用于判断是否需要反转排序方向
    int i = 0; // 初始化索引，用于遍历排序规则
    for (String clusteringKeyName : tableMetadata.getClusteringKeyNames()) { // 遍历表中的所有聚类键
      if (i < orderings.size()) { // 如果当前索引小于已有排序规则的数量
        Scan.Ordering ordering = orderings.get(i++); // 获取当前的排序规则
        if (reverse == null) { // 如果反转标志还未设置
          reverse = // 设置反转标志，判断当前排序方向是否与表元数据中的聚类顺序相反
              ordering.getOrder() != tableMetadata.getClusteringOrder(ordering.getColumnName());
        }
      } else { // 如果当前索引大于等于已有排序规则的数量
        Scan.Ordering.Order order = tableMetadata.getClusteringOrder(clusteringKeyName); // 从表元数据中获取当前聚类键的排序顺序

        if (reverse != null && reverse) { // 如果需要反转排序方向
          if (order == Scan.Ordering.Order.ASC) { // 如果原顺序是升序
            order = Scan.Ordering.Order.DESC; // 改为降序
          } else { // 如果原顺序是降序
            order = Scan.Ordering.Order.ASC; // 改为升序
          }
        }
        orderingList.add( // 将新的排序规则添加到排序规则列表中
            order == Scan.Ordering.Order.ASC // 根据排序顺序创建升序或降序规则
                ? Scan.Ordering.asc(clusteringKeyName)
                : Scan.Ordering.desc(clusteringKeyName));
      }
    }

    return " ORDER BY " // 返回ORDER BY关键字
        + orderingList.stream() // 将排序规则列表转换为流
            .map(o -> rdbEngine.enclose(o.getColumnName()) + " " + o.getOrder()) // 将每个排序规则转换为"列名 排序方向"的格式
            .collect(Collectors.joining(",")); // 用逗号连接所有排序规则
  }

  private String crossPartitionOrderBySqlString() { // 生成跨分区查询的ORDER BY排序SQL字符串
    if (orderings.isEmpty()) { // 如果排序规则列表为空
      return ""; // 返回空字符串，不添加ORDER BY子句
    }

    return " ORDER BY " // 返回ORDER BY关键字
        + orderings.stream() // 将排序规则列表转换为流
            .map(o -> rdbEngine.enclose(o.getColumnName()) + " " + o.getOrder()) // 将每个排序规则转换为"列名 排序方向"的格式
            .collect(Collectors.joining(",")); // 用逗号连接所有排序规则
  }

  @Override
  public void bind(PreparedStatement preparedStatement) throws SQLException { // 将查询参数绑定到PreparedStatement中
    PreparedStatementBinder binder = // 创建PreparedStatementBinder实例，用于绑定参数
        new PreparedStatementBinder(preparedStatement, tableMetadata, rdbEngine);
    if (partitionKey.isPresent()) { // 如果存在分区键
      for (Column<?> column : partitionKey.get().getColumns()) { // 遍历分区键的所有列
        column.accept(binder); // 使用访问者模式将列的值绑定到PreparedStatement
        binder.throwSQLExceptionIfOccurred(); // 检查是否发生SQL异常，如果有则抛出
      }
    }

    if (clusteringKey.isPresent()) { // 如果存在聚类键
      for (Column<?> column : clusteringKey.get().getColumns()) { // 遍历聚类键的所有列
        column.accept(binder); // 使用访问者模式将列的值绑定到PreparedStatement
        binder.throwSQLExceptionIfOccurred(); // 检查是否发生SQL异常，如果有则抛出
      }
    }

    if (commonClusteringKey.isPresent()) { // 如果存在公共聚类键
      for (Column<?> column : commonClusteringKey.get().getColumns()) { // 遍历公共聚类键的所有列
        column.accept(binder); // 使用访问者模式将列的值绑定到PreparedStatement
        binder.throwSQLExceptionIfOccurred(); // 检查是否发生SQL异常，如果有则抛出
      }
    }

    if (startColumn.isPresent()) { // 如果存在起始列
      startColumn.get().accept(binder); // 使用访问者模式将起始列的值绑定到PreparedStatement
      binder.throwSQLExceptionIfOccurred(); // 检查是否发生SQL异常，如果有则抛出
    }

    if (endColumn.isPresent()) { // 如果存在结束列
      endColumn.get().accept(binder); // 使用访问者模式将结束列的值绑定到PreparedStatement
      binder.throwSQLExceptionIfOccurred(); // 检查是否发生SQL异常，如果有则抛出
    }

    for (Conjunction conjunction : conjunctions) { // 遍历所有条件合取
      for (ConditionalExpression condition : conjunction.getConditions()) { // 遍历每个合取中的所有条件表达式
        if ((condition.getOperator().equals(Operator.LIKE) // 如果操作符是LIKE
            || condition.getOperator().equals(Operator.NOT_LIKE))) { // 或者操作符是NOT LIKE
          binder.bindLikeClause((LikeExpression) condition); // 使用专门的LIKE子句绑定方法
        } else if (!condition.getColumn().hasNullValue()) { // 如果列的值不为null
          condition.getColumn().accept(binder); // 使用访问者模式将列的值绑定到PreparedStatement
        }
        binder.throwSQLExceptionIfOccurred(); // 检查是否发生SQL异常，如果有则抛出
      }
    }
  }
}