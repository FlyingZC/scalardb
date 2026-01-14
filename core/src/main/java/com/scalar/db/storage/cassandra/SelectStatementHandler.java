package com.scalar.db.storage.cassandra;

import static com.datastax.driver.core.Metadata.quoteIfNecessary;
import static com.datastax.driver.core.querybuilder.QueryBuilder.bindMarker;
import static com.datastax.driver.core.querybuilder.QueryBuilder.eq;
import static com.datastax.driver.core.querybuilder.QueryBuilder.gt;
import static com.datastax.driver.core.querybuilder.QueryBuilder.gte;
import static com.datastax.driver.core.querybuilder.QueryBuilder.lt;
import static com.datastax.driver.core.querybuilder.QueryBuilder.lte;
import static com.datastax.driver.core.querybuilder.QueryBuilder.select;

import com.datastax.driver.core.BoundStatement;
import com.datastax.driver.core.PreparedStatement;
import com.datastax.driver.core.ResultSet;
import com.datastax.driver.core.Session;
import com.datastax.driver.core.querybuilder.Ordering;
import com.datastax.driver.core.querybuilder.QueryBuilder;
import com.datastax.driver.core.querybuilder.Select;
import com.scalar.db.api.Get;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Scan;
import com.scalar.db.api.ScanAll;
import com.scalar.db.api.Selection;
import com.scalar.db.common.CoreError;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.Column;
import com.scalar.db.io.Key;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.ThreadSafe;

/**
 * A handler class for select statement
 *
 * @author Hiroyuki Yamada
 */
@ThreadSafe
public class SelectStatementHandler extends StatementHandler { // Cassandra SELECT 语句处理器，负责构建和执行 Get/Scan/ScanAll 操作对应的 CQL 查询，继承自 StatementHandler 基类

  private final int fetchSize; // 每次从 Cassandra 获取的行数，用于控制分页查询的批量大小

  /**
   * Constructs {@code SelectStatementHandler} with the specified {@code Session}
   *
   * @param session session to be used with this statement
   * @param fetchSize the number of rows to be fetched at once
   */
  public SelectStatementHandler(Session session, int fetchSize) { // 构造函数，初始化 SELECT 语句处理器，接收 Cassandra 会话和每次获取的行数
    super(session); // 调用父类 StatementHandler 的构造函数，传入 Cassandra 会话
    this.fetchSize = fetchSize; // 保存每次获取的行数配置
  }

  @Override
  @Nonnull
  public ResultSet handle(Operation operation) throws ExecutionException { // 处理选择操作（Get/Scan/ScanAll），返回查询结果集，是外部调用的入口方法
    try { // 捕获运行时异常，转换为 ScalarDB 的执行异常
      return handleInternal(operation); // 调用内部处理方法执行实际查询逻辑
    } catch (RuntimeException e) { // 捕获 Cassandra 驱动可能抛出的运行时异常
      throw new ExecutionException( // 抛出 ScalarDB 标准的执行异常，包含 Cassandra 错误信息
          CoreError.CASSANDRA_ERROR_OCCURRED_IN_SELECTION.buildMessage(e.getMessage()), e); // 使用核心错误构建器生成错误消息
    }
  }

  @Override
  @Nonnull
  protected PreparedStatement prepare(Operation operation) { // 准备预编译语句，根据操作类型（Get/Scan/ScanAll）构建对应的 CQL SELECT 语句
    checkArgument(operation, Get.class, Scan.class, ScanAll.class); // 检查操作类型是否为支持的类型（Get、Scan 或 ScanAll）
    Select select; // 声明 Cassandra 的 Select 对象，用于构建查询语句

    if (operation instanceof Get) { // 如果操作是 Get 类型
      select = prepare((Get) operation); // 调用 prepare 方法构建 Get 操作的 SELECT 语句
    } else if (operation instanceof ScanAll) { // 如果操作是 ScanAll 类型（全表扫描）
      select = prepare((ScanAll) operation); // 调用 prepare 方法构建 ScanAll 操作的 SELECT 语句
    } else { // 否则是 Scan 类型（带范围条件的扫描）
      select = prepare((Scan) operation); // 调用 prepare 方法构建 Scan 操作的 SELECT 语句
    }

    return prepare(select.getQueryString()); // 将生成的 CQL 查询字符串预编译为 PreparedStatement 并返回
  }

  @Override
  @Nonnull
  protected BoundStatement bind(PreparedStatement prepared, Operation operation) { // 绑定参数到预编译语句，根据操作类型绑定不同的参数值
    checkArgument(operation, Get.class, Scan.class, ScanAll.class); // 检查操作类型是否为支持的类型
    if (operation instanceof Get) { // 如果操作是 Get 类型
      return bind(prepared.bind(), (Get) operation); // 绑定 Get 操作的参数（分区键和聚类键）
    } else if (operation instanceof ScanAll) { // 如果操作是 ScanAll 类型
      return prepared.bind(); // ScanAll 不需要绑定任何参数（全表扫描）
    } else { // 否则是 Scan 类型
      return bind(prepared.bind(), (Scan) operation); // 绑定 Scan 操作的参数（分区键和范围条件）
    }
  }

  @Override
  @Nonnull
  protected ResultSet execute(BoundStatement bound, Operation operation) { // 执行绑定参数后的语句，返回查询结果集
    bound.setFetchSize(fetchSize); // 设置每次获取的行数，实现分页查询
    return session.execute(bound); // 通过 Cassandra 会话执行查询并返回结果集
  }

  @Override
  protected void overwriteConsistency(BoundStatement bound, Operation operation) { // 覆盖一致性级别（本实现中为空，不覆盖）
    // nothing to overwrite
  }

  private Select prepare(Get get) { // 准备 Get 操作的 SELECT 语句
    Select select = getSelect(get); // 构建 SELECT 子句（包括表名和投影列）
    setPredicates(select.where(), get); // 设置 WHERE 条件（分区键和聚类键的等值条件）

    return select; // 返回构建好的 Select 对象
  }

  private Select prepare(Scan scan) { // 准备 Scan 操作的 SELECT 语句
    Select select = getSelect(scan); // 构建 SELECT 子句（包括表名和投影列）
    createStatement(select.where(), scan); // 创建 WHERE 条件（分区键和范围条件）

    List<Ordering> orderings = getOrderings(scan.getOrderings()); // 获取排序条件列表
    if (!orderings.isEmpty()) { // 如果有排序条件
      select.orderBy(orderings.toArray(new Ordering[0])); // 将排序条件添加到 SELECT 语句中
    }

    if (scan.getLimit() > 0) { // 如果设置了限制行数
      select.limit(scan.getLimit()); // 将 LIMIT 子句添加到 SELECT 语句中
    }

    return select; // 返回构建好的 Select 对象
  }

  private Select prepare(ScanAll scanAll) { // 准备 ScanAll 操作的 SELECT 语句（全表扫描）
    Select select = getSelect(scanAll); // 构建 SELECT 子句（包括表名和投影列）

    if (scanAll.getLimit() > 0) { // 如果设置了限制行数
      select.limit(scanAll.getLimit()); // 将 LIMIT 子句添加到 SELECT 语句中
    }

    return select; // 返回构建好的 Select 对象
  }

  private Select getSelect(Selection sel) { // 构建 SELECT 子句的基础结构（表名和投影列）
    Select.Selection selection = select(); // 创建 Cassandra 的 Selection 对象

    setProjections(selection, sel.getProjections()); // 设置投影列（SELECT 后的列名列表）
    return selection.from( // 构建完整的 SELECT 语句，指定表名
        quoteIfNecessary(sel.forNamespace().get()), quoteIfNecessary(sel.forTable().get())); // 引用命名空间和表名（必要时添加引号）
  }

  private void setProjections(Select.Selection selection, List<String> projections) { // 设置投影列（SELECT 后的列名）
    if (projections.isEmpty()) { // 如果没有指定投影列
      selection.all(); // 使用 SELECT * 查询所有列
    } else { // 否则
      projections.forEach(v -> selection.column(quoteIfNecessary(v))); // 为每个投影列添加列名（必要时添加引号）
    }
  }

  private void setPredicates(Select.Where statement, Get get) { // 设置 Get 操作的 WHERE 条件（等值条件）
    setKey(statement, Optional.of(get.getPartitionKey())); // 添加分区键的等值条件
    setKey(statement, get.getClusteringKey()); // 添加聚类键的等值条件（如果存在）
  }

  private void createStatement(Select.Where statement, Scan scan) { // 创建 Scan 操作的 WHERE 条件（分区键和范围条件）
    setKey(statement, Optional.of(scan.getPartitionKey())); // 添加分区键的等值条件
    Set<String> traveledEqualKeySet = new HashSet<>(); // 创建集合，用于记录在 start 条件中已经设置为等值的聚类键列名

    setStart(statement, scan, traveledEqualKeySet); // 设置范围起始条件（start clustering key）
    setEnd(statement, scan, traveledEqualKeySet); // 设置范围结束条件（end clustering key）
  }

  private void setKey(Select.Where statement, Optional<Key> key) { // 设置键的等值条件（分区键或聚类键）
    key.ifPresent( // 如果键存在
        k -> // 对键进行处理
            k.getColumns() // 获取键的所有列
                .forEach(v -> statement.and(eq(quoteIfNecessary(v.getName()), bindMarker())))); // 为每列添加等值条件，使用绑定标记作为参数占位符
  }

  private void setStart(Select.Where statement, Scan scan, Set<String> traveledEqualKeySet) { // 设置范围起始条件（start clustering key）
    if (!scan.getStartClusteringKey().isPresent()) { // 如果没有设置起始聚类键
      return; // 直接返回，不添加起始条件
    }

    scan.getStartClusteringKey() // 获取起始聚类键
        .ifPresent( // 如果存在
            k -> { // 对起始聚类键进行处理
              List<Column<?>> start = k.getColumns(); // 获取起始聚类键的所有列
              IntStream.range(0, start.size()) // 遍历每一列
                  .forEach( // 对每一列进行处理
                      i -> { // 当前列的索引
                        String clusteringKeyName = quoteIfNecessary(start.get(i).getName()); // 获取列名并添加引号（如果需要）
                        if (i == (start.size() - 1)) { // 如果是最后一列
                          if (scan.getStartInclusive()) { // 如果起始条件是包含的（>=）
                            statement.and(gte(clusteringKeyName, bindMarker())); // 添加大于等于条件，使用绑定标记
                          } else { // 否则是不包含的（>）
                            statement.and(gt(clusteringKeyName, bindMarker())); // 添加大于条件，使用绑定标记
                          }
                        } else { // 如果不是最后一列
                          statement.and(eq(clusteringKeyName, bindMarker())); // 添加等值条件，使用绑定标记
                          traveledEqualKeySet.add(clusteringKeyName); // 将列名添加到已设置等值的集合中，避免在 end 条件中重复设置
                        }
                      });
            });
  }

  private void setEnd(Select.Where statement, Scan scan, Set<String> traveledEqualKeySet) { // 设置范围结束条件（end clustering key）
    if (!scan.getEndClusteringKey().isPresent()) { // 如果没有设置结束聚类键
      return; // 直接返回，不添加结束条件
    }

    scan.getEndClusteringKey() // 获取结束聚类键
        .ifPresent( // 如果存在
            k -> { // 对结束聚类键进行处理
              List<Column<?>> end = k.getColumns(); // 获取结束聚类键的所有列
              IntStream.range(0, end.size()) // 遍历每一列
                  .forEach( // 对每一列进行处理
                      i -> { // 当前列的索引
                        String clusteringKeyName = quoteIfNecessary(end.get(i).getName()); // 获取列名并添加引号（如果需要）
                        if (i == (end.size() - 1)) { // 如果是最后一列
                          if (scan.getEndInclusive()) { // 如果结束条件是包含的（<=）
                            statement.and(lte(clusteringKeyName, bindMarker())); // 添加小于等于条件，使用绑定标记
                          } else { // 否则是不包含的（<）
                            statement.and(lt(clusteringKeyName, bindMarker())); // 添加小于条件，使用绑定标记
                          }
                        } else { // 如果不是最后一列
                          if (!traveledEqualKeySet.contains(clusteringKeyName)) { // 如果该列没有在 start 条件中设置为等值
                            statement.and(eq(clusteringKeyName, bindMarker())); // 添加等值条件，使用绑定标记
                          }
                        }
                      });
            });
  }

  private BoundStatement bind(BoundStatement bound, Get get) { // 绑定 Get 操作的参数值到预编译语句
    ValueBinder binder = new ValueBinder(bound); // 创建值绑定器，用于将 ScalarDB 的列值绑定到 Cassandra 的参数

    // bind in the prepared order
    get.getPartitionKey().getColumns().forEach(c -> c.accept(binder)); // 按照预编译语句的顺序绑定分区键的列值
    get.getClusteringKey().ifPresent(k -> k.getColumns().forEach(c -> c.accept(binder))); // 如果存在聚类键，按照顺序绑定聚类键的列值

    return bound; // 返回绑定参数后的语句
  }

  private BoundStatement bind(BoundStatement bound, Scan scan) { // 绑定 Scan 操作的参数值到预编译语句
    ValueBinder binder = new ValueBinder(bound); // 创建值绑定器，用于将 ScalarDB 的列值绑定到 Cassandra 的参数

    // bind in the prepared order
    scan.getPartitionKey().getColumns().forEach(c -> c.accept(binder)); // 按照预编译语句的顺序绑定分区键的列值

    Set<String> traveledEqualKeySet = new HashSet<>(); // 创建集合，用于记录在 start 条件中已经绑定的聚类键列名
    bindStart(binder, scan, traveledEqualKeySet); // 绑定起始条件的参数值
    bindEnd(binder, scan, traveledEqualKeySet); // 绑定结束条件的参数值

    return bound; // 返回绑定参数后的语句
  }

  private void bindStart(ValueBinder binder, Scan scan, Set<String> traveledEqualKeySet) { // 绑定起始条件的参数值
    scan.getStartClusteringKey() // 获取起始聚类键
        .ifPresent( // 如果存在
            k -> { // 对起始聚类键进行处理
              List<Column<?>> start = k.getColumns(); // 获取起始聚类键的所有列
              IntStream.range(0, start.size()) // 遍历每一列
                  .forEach( // 对每一列进行处理
                      i -> { // 当前列的索引
                        if (i != (start.size() - 1)) { // 如果不是最后一列
                          traveledEqualKeySet.add(start.get(i).getName()); // 将列名添加到已绑定集合中
                        }
                        start.get(i).accept(binder); // 使用绑定器绑定当前列的值
                      });
            });
  }

  private void bindEnd(ValueBinder binder, Scan scan, Set<String> traveledEqualKeySet) { // 绑定结束条件的参数值
    scan.getEndClusteringKey() // 获取结束聚类键
        .ifPresent( // 如果存在
            k -> { // 对结束聚类键进行处理
              List<Column<?>> end = k.getColumns(); // 获取结束聚类键的所有列
              IntStream.range(0, end.size()) // 遍历每一列
                  .forEach( // 对每一列进行处理
                      i -> { // 当前列的索引
                        if (i == (end.size() - 1)) { // 如果是最后一列
                          end.get(i).accept(binder); // 使用绑定器绑定当前列的值
                        } else { // 如果不是最后一列
                          if (!traveledEqualKeySet.contains(end.get(i).getName())) { // 如果该列没有在 start 条件中绑定过
                            end.get(i).accept(binder); // 使用绑定器绑定当前列的值
                          }
                        }
                      });
            });
  }

  private Ordering getOrdering(Scan.Ordering ordering) { // 将 ScalarDB 的排序条件转换为 Cassandra 的 Ordering 对象
    switch (ordering.getOrder()) { // 根据排序方向进行切换
      case ASC: // 如果是升序
        return QueryBuilder.asc(quoteIfNecessary(ordering.getColumnName())); // 返回 Cassandra 的升序 Ordering 对象
      case DESC: // 如果是降序
        return QueryBuilder.desc(quoteIfNecessary(ordering.getColumnName())); // 返回 Cassandra 的降序 Ordering 对象
      default: // 其他情况（理论上不会执行）
        throw new AssertionError("Unsupported ordering is specified: " + ordering.getOrder()); // 抛出断言错误，表示不支持的排序类型
    }
  }

  private List<Ordering> getOrderings(List<Scan.Ordering> scanOrderings) { // 将 ScalarDB 的排序条件列表转换为 Cassandra 的 Ordering 列表
    List<Ordering> orderings = new ArrayList<>(scanOrderings.size()); // 创建 Ordering 列表，预分配容量
    scanOrderings.forEach(o -> orderings.add(getOrdering(o))); // 遍历每个排序条件，转换为 Cassandra 的 Ordering 对象
    return orderings; // 返回转换后的 Ordering 列表
  }
}
