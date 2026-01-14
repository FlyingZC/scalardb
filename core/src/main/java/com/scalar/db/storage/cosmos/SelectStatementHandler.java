package com.scalar.db.storage.cosmos; // Cosmos数据库存储包，包含Cosmos DB相关的StatementHandler实现

import static com.scalar.db.storage.cosmos.CosmosUtils.quoteKeyword; // 静态导入CosmosUtils的quoteKeyword方法，用于给关键字添加引号

import com.azure.cosmos.CosmosClient; // Azure Cosmos DB客户端，用于与Cosmos DB服务交互
import com.azure.cosmos.CosmosException; // Cosmos DB异常类，封装了Cosmos DB操作时可能抛出的异常
import com.azure.cosmos.models.CosmosQueryRequestOptions; // Cosmos DB查询请求选项，用于配置查询参数如分区键、缓冲项数等
import com.azure.cosmos.models.FeedResponse; // Cosmos DB分页响应，包含查询结果的一页数据和续令牌
import com.azure.cosmos.models.PartitionKey; // Cosmos DB分区键，用于标识数据所在的物理分区
import com.scalar.db.api.Get; // ScalarDB的Get操作接口，用于查询单条记录
import com.scalar.db.api.Scan; // ScalarDB的Scan操作接口，用于扫描多条记录
import com.scalar.db.api.Scan.Ordering.Order; // Scan排序枚举，定义ASC升序和DESC降序
import com.scalar.db.api.ScanAll; // ScanAll操作，扫描整个表或分区而不限定范围
import com.scalar.db.api.Scanner; // Scanner接口，用于遍历查询结果
import com.scalar.db.api.Selection; // Selection是Get和Scan的父接口，表示选择操作
import com.scalar.db.api.TableMetadata; // 表元数据，包含表的结构信息如分区键、聚集键、列定义等
import com.scalar.db.common.CoreError; // ScalarDB核心错误枚举，定义了各种错误类型和错误消息模板
import com.scalar.db.common.EmptyScanner; // 空Scanner实现，用于没有结果的情况
import com.scalar.db.common.TableMetadataManager; // 表元数据管理器，负责获取和缓存表元数据
import com.scalar.db.exception.storage.ExecutionException; // 存储执行异常，表示存储层操作失败
import com.scalar.db.io.Column; // Column类，表示一个数据列及其值
import com.scalar.db.util.ScalarDbUtils; // ScalarDB工具类，提供各种通用工具方法
import java.util.ArrayList; // ArrayList动态数组实现
import java.util.Iterator; // Iterator迭代器接口
import java.util.List; // List集合接口
import java.util.stream.Collectors; // Collectors流收集器工具类
import java.util.stream.IntStream; // IntStream整数流接口
import java.util.stream.Stream; // Stream流接口
import javax.annotation.Nonnull; // Nonnull注解，标记返回值或参数不能为null
import javax.annotation.concurrent.ThreadSafe; // ThreadSafe注解，标记类是线程安全的
import org.jooq.Field; // JOOQ Field类，表示SQL字段
import org.jooq.SQLDialect; // JOOQ SQL方言枚举
import org.jooq.SelectConditionStep; // JOOQ SelectConditionStep，表示带WHERE条件的SELECT语句构建步骤
import org.jooq.SelectJoinStep; // JOOQ SelectJoinStep，表示带JOIN的SELECT语句构建步骤
import org.jooq.SelectWhereStep; // JOOQ SelectWhereStep，表示可以添加WHERE条件的SELECT语句构建步骤
import org.jooq.conf.ParamType; // JOOQ ParamType枚举，定义SQL参数的类型如INLINED内联或NAMED命名参数
import org.jooq.impl.DSL; // JOOQ DSL类，提供构建SQL语句的静态方法入口

/**
 * A handler class for select statements // Select语句处理器类，负责处理Cosmos DB的SELECT查询操作
 *
 * @author Yuji Ito // 作者信息
 */
@ThreadSafe // 标记此类为线程安全的，可以在多线程环境下安全使用
public class SelectStatementHandler extends StatementHandler { // SelectStatementHandler类，继承自StatementHandler基类，专门处理SELECT查询

  private final int fetchSize; // 每次从Cosmos DB获取的记录数，用于分页查询控制内存使用

  public SelectStatementHandler( // 构造函数，初始化SelectStatementHandler实例
      CosmosClient client, TableMetadataManager metadataManager, int fetchSize) { // 参数：Cosmos客户端、表元数据管理器、每次获取的记录数
    super(client, metadataManager); // 调用父类StatementHandler的构造函数，初始化client和metadataManager
    this.fetchSize = fetchSize; // 保存fetchSize到成员变量
  }

  /**
   * Executes the specified {@code Selection} // 执行指定的Selection操作（Get或Scan）
   *
   * @param selection a {@code Selection} to execute // 要执行的Selection对象
   * @return a {@code Scanner} // 返回Scanner用于遍历查询结果
   * @throws ExecutionException if the execution fails // 如果执行失败则抛出ExecutionException异常
   */
  @Nonnull // 标记返回值不能为null
  protected Scanner handle(Selection selection) throws ExecutionException { // handle方法，根据Selection类型执行相应的查询操作
    TableMetadata tableMetadata = metadataManager.getTableMetadata(selection); // 从元数据管理器获取表的元数据信息
    try { // 开始try块，捕获可能的Cosmos异常
      if (selection instanceof Get) { // 判断selection是否是Get操作
        return executeRead((Get) selection, tableMetadata); // 如果是Get，调用executeRead方法执行点读操作
      } else { // 如果不是Get
        return executeQuery((Scan) selection, tableMetadata); // 则调用executeQuery方法执行扫描查询操作
      }
    } catch (CosmosException e) { // 捕获Cosmos DB异常
      if (e.getStatusCode() == CosmosErrorCode.NOT_FOUND.get()) { // 判断是否是404未找到错误
        return new EmptyScanner(); // 如果是未找到，返回空Scanner
      }

      throw new ExecutionException( // 抛出ExecutionException异常
          CoreError.COSMOS_ERROR_OCCURRED_IN_SELECTION.buildMessage(e.getMessage()), e); // 使用核心错误枚举构建错误消息
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 抛出ExecutionException异常
          CoreError.COSMOS_ERROR_OCCURRED_IN_SELECTION.buildMessage(e.getMessage()), e); // 使用核心错误枚举构建错误消息
    }
  }

  private Scanner executeRead(Get get, TableMetadata tableMetadata) throws CosmosException { // executeRead方法，执行Get点读操作
    CosmosOperation cosmosOperation = new CosmosOperation(get, tableMetadata); // 创建CosmosOperation对象，封装Get操作和表元数据
    cosmosOperation.checkArgument(Get.class); // 检查操作参数是否有效

    if (ScalarDbUtils.isSecondaryIndexSpecified(get, tableMetadata)) { // 判断是否指定了二级索引
      return executeReadWithIndex(get, tableMetadata); // 如果使用了二级索引，调用executeReadWithIndex方法通过索引读取
    }

    PartitionKey partitionKey = cosmosOperation.getCosmosPartitionKey(); // 获取Cosmos DB的分区键

    if (get.getProjections().isEmpty()) { // 判断是否没有指定投影字段（即查询所有字段）
      String id = cosmosOperation.getId(); // 获取记录的ID
      Record record = getContainer(get).readItem(id, partitionKey, Record.class).getItem(); // 直接使用readItem API读取单条记录
      return new SingleRecordScanner( // 返回单记录Scanner
          record, new ResultInterpreter(get.getProjections(), tableMetadata)); // 传入记录和结果解释器
    }

    String query = // 构建SQL查询字符串
        makeQueryWithProjections(get, tableMetadata) // 首先构建带投影的SELECT语句
            .where( // 添加WHERE条件
                DSL.field("r.concatenatedPartitionKey") // 条件1：拼接的分区键等于操作中的值
                    .eq(cosmosOperation.getConcatenatedPartitionKey()),
                DSL.field("r.id").eq(cosmosOperation.getId())) // 条件2：记录ID等于操作中的值
            .getSQL(ParamType.INLINED); // 生成内联参数的SQL字符串
    CosmosQueryRequestOptions options = // 创建查询请求选项
        new CosmosQueryRequestOptions().setPartitionKey(partitionKey); // 设置分区键以优化查询性能

    return executeQuery(get, tableMetadata, query, options); // 调用executeQuery方法执行查询
  }

  private Scanner executeReadWithIndex(Selection selection, TableMetadata tableMetadata) // executeReadWithIndex方法，使用二级索引执行读取操作
      throws CosmosException { // 可能抛出CosmosException异常
    String query = makeQueryWithIndex(selection, tableMetadata); // 构建使用索引的查询语句
    return executeQuery(selection, tableMetadata, query); // 执行查询并返回Scanner
  }

  private Scanner executeQuery(Scan scan, TableMetadata tableMetadata) throws CosmosException { // executeQuery方法，执行Scan扫描查询操作
    CosmosOperation cosmosOperation = new CosmosOperation(scan, tableMetadata); // 创建CosmosOperation对象，封装Scan操作和表元数据
    String query; // 声明查询字符串变量
    CosmosQueryRequestOptions options; // 声明查询选项变量

    if (scan instanceof ScanAll) { // 判断是否是ScanAll操作（扫描全表）
      query = makeQueryWithProjections(scan, tableMetadata).getSQL(ParamType.INLINED); // 构建不带任何条件的查询语句
      options = new CosmosQueryRequestOptions(); // 创建空的查询选项
    } else if (ScalarDbUtils.isSecondaryIndexSpecified(scan, tableMetadata)) { // 判断是否指定了二级索引
      query = makeQueryWithIndex(scan, tableMetadata); // 构建使用索引的查询语句
      options = new CosmosQueryRequestOptions(); // 创建空的查询选项
    } else { // 普通的Scan操作
      query = makeQueryWithCondition(tableMetadata, cosmosOperation, scan); // 构建带分区键和聚集键条件的查询语句
      options = // 创建查询选项
          new CosmosQueryRequestOptions().setPartitionKey(cosmosOperation.getCosmosPartitionKey()); // 设置分区键以优化查询性能
    }

    if (scan.getLimit() > 0) { // 判断是否设置了返回结果数量限制
      // Add limit as a string // 将limit作为字符串添加到查询中
      // because JOOQ doesn't support OFFSET LIMIT clause which Cosmos DB requires // 因为JOOQ不支持Cosmos DB所需的OFFSET LIMIT语法
      query += " offset 0 limit " + scan.getLimit(); // 手动拼接offset 0 limit子句，限制返回结果数量
    }

    return executeQuery(scan, tableMetadata, query, options); // 调用executeQuery方法执行查询并返回Scanner
  }

  private String makeQueryWithCondition( // makeQueryWithCondition方法，构建带条件的查询语句
      TableMetadata tableMetadata, CosmosOperation cosmosOperation, Scan scan) { // 参数：表元数据、Cosmos操作对象、Scan操作
    String concatenatedPartitionKey = cosmosOperation.getConcatenatedPartitionKey(); // 获取拼接的分区键值
    SelectConditionStep<org.jooq.Record> select = // 创建带WHERE条件的SELECT语句构建器
        makeQueryWithProjections(scan, tableMetadata) // 首先构建带投影的SELECT语句
            .where(DSL.field("r.concatenatedPartitionKey").eq(concatenatedPartitionKey)); // 添加分区键等值条件

    setStart(select, scan); // 设置聚集键的起始范围条件
    setEnd(select, scan); // 设置聚集键的结束范围条件

    setOrderings(select, scan.getOrderings(), tableMetadata); // 设置排序条件

    return select.getSQL(ParamType.INLINED); // 生成内联参数的SQL字符串并返回
  }

  private SelectJoinStep<org.jooq.Record> makeQueryWithProjections( // makeQueryWithProjections方法，构建带投影字段的SELECT语句
      Selection selection, TableMetadata tableMetadata) { // 参数：Selection操作、表元数据
    if (selection.getProjections().isEmpty()) { // 判断是否没有指定投影字段
      return DSL.using(SQLDialect.DEFAULT).select().from("Record r"); // 如果没有投影，返回SELECT * FROM Record r
    }

    List<String> projectedFields = new ArrayList<>(); // 创建投影字段列表

    // To project the required columns, we build a JSON object with the same structure as the // 为了投影所需的列，我们构建一个与Record.class结构相同的JSON对象
    // `Record.class`so that each field can be deserialized properly into a `Record.class` object. // 这样每个字段都能正确反序列化为Record.class对象
    // For example, the projected field "r.id" will be mapped to the `Record.id` attribute // 例如，投影字段"r.id"将被映射到Record.id属性
    projectedFields.add("r.id"); // 添加id字段到投影列表
    projectedFields.add("r.concatenatedPartitionKey"); // 添加拼接分区键字段到投影列表

    // Project partition key columns // 投影分区键列
    addJsonFormattedProjectionsFieldForAttribute( // 调用方法添加JSON格式的分区键投影
        projectedFields, // 投影字段列表
        "partitionKey", // Record类中的属性名称
        selection.getProjections().stream().filter(tableMetadata.getPartitionKeyNames()::contains)); // 过滤出属于分区键的投影列

    // Project clustering key columns // 投影聚集键列
    addJsonFormattedProjectionsFieldForAttribute( // 调用方法添加JSON格式的聚集键投影
        projectedFields, // 投影字段列表
        "clusteringKey", // Record类中的属性名称
        selection.getProjections().stream() // 获取投影列流
            .filter(tableMetadata.getClusteringKeyNames()::contains)); // 过滤出属于聚集键的投影列

    // Project non-primary key columns // 投影非主键列（普通值列）
    addJsonFormattedProjectionsFieldForAttribute( // 调用方法添加JSON格式的普通值投影
        projectedFields, // 投影字段列表
        "values", // Record类中的属性名称
        selection.getProjections().stream() // 获取投影列流
            .filter( // 过滤条件
                c -> // 列名c
                    !tableMetadata.getPartitionKeyNames().contains(c) // 不属于分区键
                        && !tableMetadata.getClusteringKeyNames().contains(c))); // 且不属于聚集键

    return DSL.using(SQLDialect.DEFAULT) // 使用默认SQL方言创建DSL上下文
        .select(projectedFields.stream().map(DSL::field).collect(Collectors.toList())) // 将投影字段列表转换为JOOQ Field列表并构建SELECT
        .from("Record r"); // 指定从Record表查询，别名为r
  }

  private void addJsonFormattedProjectionsFieldForAttribute( // addJsonFormattedProjectionsFieldForAttribute方法，添加JSON格式的投影字段
      List<String> projectedFields, String rootAttributeName, Stream<String> projectedColumnNames) { // 参数：投影字段列表、根属性名、投影列名流
    // If rootAttributeName="partitionKey", the following will be mapped to the // 如果rootAttributeName="partitionKey"，以下内容将在查询结果反序列化时映射到
    // "Record.partitionKey" map upon the query result deserialization. // Record.partitionKey映射
    // For example, to project the partition keys c1 and c2, the partitionKey field will be // 例如，要投影分区键c1和c2，partitionKey字段将是
    // `{"c1": r.partitionKey["c1"], "c2":r.partitionKey["c2"]} as partitionKey` // {"c1": r.partitionKey["c1"], "c2":r.partitionKey["c2"]} as partitionKey

    // Besides, since the Jooq parser consumes curly brace character as they are treated as // 此外，由于JOOQ解析器会消耗花括号字符，因为它们被视为
    // placeholder, each curly brace need to be doubled "{{" to have a single curly brace "{" // 占位符，每个花括号需要双写"{{"才能在生成的SQL查询中保留单个花括号"{"
    // present in the generated sql query // 在生成的SQL查询中
    List<String> projectedColumnsToJson = // 将投影列转换为JSON格式
        projectedColumnNames // 投影列名流
            .map( // 映射每个列名
                columnName -> // 列名
                    "\"" // 开始JSON键的引号
                        + columnName // 列名作为键
                        + "\":r." // 键值分隔符和Record别名
                        + rootAttributeName // 根属性名（partitionKey、clusteringKey或values）
                        + CosmosUtils.quoteKeyword(columnName)) // 给列名添加引号以处理特殊字符
            .collect(Collectors.toList()); // 收集为列表

    if (!projectedColumnsToJson.isEmpty()) { // 判断是否有需要投影的列
      projectedFields.add( // 添加JSON格式的投影字段到列表
          "{{" + String.join(",", projectedColumnsToJson) + "}} as " + rootAttributeName); // 拼接JSON对象并添加别名，双花括号转义
    }
  }

  private void setStart(SelectConditionStep<org.jooq.Record> select, Scan scan) { // setStart方法，设置聚集键的起始范围条件
    scan.getStartClusteringKey() // 获取起始聚集键
        .ifPresent( // 如果存在起始聚集键
            k -> { // 执行lambda表达式处理起始键
              ValueBinder binder = new ValueBinder(); // 创建值绑定器，用于将Column值绑定到SQL条件
              List<Column<?>> start = k.getColumns(); // 获取起始聚集键的所有列
              IntStream.range(0, start.size()) // 创建从0到列数的整数流
                  .forEach( // 对每个索引执行操作
                      i -> { // lambda表达式，处理每一列
                        Column<?> column = start.get(i); // 获取第i列
                        Field<Object> field = // 创建JOOQ字段对象
                            DSL.field("r.clusteringKey" + quoteKeyword(column.getName())); // 构建字段引用r.clusteringKey[列名]
                        if (i == (start.size() - 1)) { // 判断是否是最后一列
                          if (scan.getStartInclusive()) { // 判断起始是否包含边界值
                            binder.set(v -> select.and(field.greaterOrEqual(v))); // 如果包含，添加>=条件
                          } else { // 如果不包含
                            binder.set(v -> select.and(field.greaterThan(v))); // 添加>条件
                          }
                        } else { // 不是最后一列
                          binder.set(v -> select.and(field.equal(v))); // 添加=条件，因为前缀必须完全匹配
                        }
                        column.accept(binder); // 让列访问值绑定器，将列值绑定到条件
                      });
            });
  }

  private void setEnd(SelectConditionStep<org.jooq.Record> select, Scan scan) { // setEnd方法，设置聚集键的结束范围条件
    if (!scan.getEndClusteringKey().isPresent()) { // 判断是否没有设置结束聚集键
      return; // 如果没有结束键，直接返回
    }

    scan.getEndClusteringKey() // 获取结束聚集键
        .ifPresent( // 如果存在结束聚集键
            k -> { // 执行lambda表达式处理结束键
              ValueBinder binder = new ValueBinder(); // 创建值绑定器，用于将Column值绑定到SQL条件
              List<Column<?>> end = k.getColumns(); // 获取结束聚集键的所有列
              IntStream.range(0, end.size()) // 创建从0到列数的整数流
                  .forEach( // 对每个索引执行操作
                      i -> { // lambda表达式，处理每一列
                        Column<?> column = end.get(i); // 获取第i列
                        Field<Object> field = // 创建JOOQ字段对象
                            DSL.field("r.clusteringKey" + quoteKeyword(column.getName())); // 构建字段引用r.clusteringKey[列名]
                        if (i == (end.size() - 1)) { // 判断是否是最后一列
                          if (scan.getEndInclusive()) { // 判断结束是否包含边界值
                            binder.set(v -> select.and(field.lessOrEqual(v))); // 如果包含，添加<=条件
                          } else { // 如果不包含
                            binder.set(v -> select.and(field.lessThan(v))); // 添加<条件
                          }
                        } else { // 不是最后一列
                          binder.set(v -> select.and(field.equal(v))); // 添加=条件，因为前缀必须完全匹配
                        }
                        column.accept(binder); // 让列访问值绑定器，将列值绑定到条件
                      });
            });
  }

  private void setOrderings( // setOrderings方法，设置查询结果的排序条件
      SelectConditionStep<org.jooq.Record> select, // SELECT语句构建器
      List<Scan.Ordering> scanOrderings, // Scan操作中指定的排序列表
      TableMetadata tableMetadata) { // 表元数据
    boolean reverse = false; // 反转标志，用于处理与表定义相反的排序
    if (!scanOrderings.isEmpty()) { // 判断是否指定了排序
      reverse = // 判断是否需要反转排序
          tableMetadata.getClusteringOrder(scanOrderings.get(0).getColumnName()) // 获取表定义中第一个排序列的顺序
              != scanOrderings.get(0).getOrder(); // 如果与Scan指定的顺序不同，则需要反转
    }

    // For partition key. To use the composite index, we always need to specify ordering for // 对于分区键，为了使用复合索引，当设置了排序时我们总是需要指定分区键的排序
    // partition key when orderings are set // 因为Cosmos DB的复合索引要求所有索引列都有明确的排序方向
    Field<Object> partitionKeyField = DSL.field("r.concatenatedPartitionKey"); // 创建分区键字段对象
    select.orderBy(reverse ? partitionKeyField.desc() : partitionKeyField.asc()); // 根据reverse标志添加分区键的升序或降序

    // For clustering keys // 对于聚集键
    for (String clusteringKeyName : tableMetadata.getClusteringKeyNames()) { // 遍历所有聚集键列名
      Field<Object> field = DSL.field("r.clusteringKey" + quoteKeyword(clusteringKeyName)); // 创建聚集键字段对象
      select.orderBy( // 添加排序条件
          tableMetadata.getClusteringOrder(clusteringKeyName) == Order.ASC // 如果表定义中该列是升序
              ? (!reverse ? field.asc() : field.desc()) // 如果不需要反转则升序，否则降序
              : (!reverse ? field.desc() : field.asc())); // 如果表定义中该列是降序，如果不需要反转则降序，否则升序
    }
  }

  private String makeQueryWithIndex(Selection selection, TableMetadata tableMetadata) { // makeQueryWithIndex方法，构建使用二级索引的查询语句
    SelectWhereStep<org.jooq.Record> select = makeQueryWithProjections(selection, tableMetadata); // 构建带投影的SELECT语句
    Column<?> column = selection.getPartitionKey().getColumns().get(0); // 获取分区键的第一列（用于索引查询）
    String fieldName; // 声明字段名变量
    if (tableMetadata.getClusteringKeyNames().contains(column.getName())) { // 判断该列是否是聚集键
      fieldName = "r.clusteringKey"; // 如果是聚集键，字段名为r.clusteringKey
    } else { // 不是聚集键
      fieldName = "r.values"; // 则是普通值列，字段名为r.values
    }
    Field<Object> field = DSL.field(fieldName + quoteKeyword(column.getName())); // 创建字段对象

    ValueBinder binder = new ValueBinder(); // 创建值绑定器
    binder.set(v -> select.where(field.eq(v))); // 设置字段等于值的条件
    column.accept(binder); // 让列访问值绑定器，将列值绑定到条件

    return select.getSQL(ParamType.INLINED); // 生成内联参数的SQL字符串并返回
  }

  private Scanner executeQuery( // executeQuery方法，执行查询并返回Scanner
      Selection selection, // Selection操作
      TableMetadata tableMetadata, // 表元数据
      String query, // SQL查询字符串
      CosmosQueryRequestOptions queryOptions) { // 查询选项
    Iterator<FeedResponse<Record>> pagesIterator = // 创建分页迭代器
        getContainer(selection) // 获取Cosmos容器
            .queryItems(query, queryOptions.setMaxBufferedItemCount(fetchSize), Record.class) // 执行查询，设置最大缓冲项数为fetchSize
            .iterableByPage(fetchSize) // 按页迭代，每页fetchSize条记录
            .iterator(); // 获取迭代器

    return new ScannerImpl( // 返回ScannerImpl实例
        pagesIterator, new ResultInterpreter(selection.getProjections(), tableMetadata)); // 传入分页迭代器和结果解释器
  }

  private Scanner executeQuery(Selection selection, TableMetadata tableMetadata, String query) { // executeQuery重载方法，使用默认查询选项执行查询
    return executeQuery(selection, tableMetadata, query, new CosmosQueryRequestOptions()); // 调用完整的executeQuery方法，传入空的查询选项
  }
} // 类结束
