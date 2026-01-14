package com.scalar.db.storage.jdbc.query; // 包声明，定义该类所在的包路径

import com.scalar.db.api.TableMetadata; // 导入TableMetadata类，用于表示表的元数据信息
import com.scalar.db.storage.jdbc.RdbEngineStrategy; // 导入RdbEngineStrategy接口，用于处理不同关系型数据库的SQL方言差异
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs注解，用于抑制静态分析工具的警告
import java.util.List; // 导入List接口，表示有序列表
import java.util.Objects; // 导入Objects类，提供对象操作工具方法

/**
 * A query builder to build SQL. // SQL查询构建器，用于构建各种类型的SQL查询语句
 *
 * @author Toshihiro Suzuki // 作者信息
 */
public final class QueryBuilder { // SQL查询构建器类，作为工厂类负责创建各种SQL查询的Builder对象，采用工厂模式封装查询构建逻辑

  private final RdbEngineStrategy rdbEngine; // 关系型数据库策略对象，用于处理不同数据库的SQL语法差异（如标识符引号、数据类型转换、LIMIT子句等）

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：允许暴露可变对象引用（外部传入的RdbEngineStrategy），因为这是有意设计的，调用方负责保证数据安全
  public QueryBuilder(RdbEngineStrategy rdbEngine) { // 构造函数，接收关系型数据库策略对象作为参数
    this.rdbEngine = Objects.requireNonNull(rdbEngine); // 使用Objects.requireNonNull确保rdbEngine参数不为null，否则抛出NullPointerException
  } // 构造函数结束

  public SelectQuery.Builder select(List<String> projections) { // 创建SELECT查询的Builder对象，用于构建查询语句
    return new SelectQuery.Builder(rdbEngine, projections); // 返回一个新的SelectQuery.Builder实例，传入数据库策略和投影列列表
  } // 方法结束

  public InsertQuery.Builder insertInto(String schema, String table, TableMetadata tableMetadata) { // 创建INSERT查询的Builder对象，用于构建插入语句
    return new InsertQuery.Builder(rdbEngine, schema, table, tableMetadata); // 返回一个新的InsertQuery.Builder实例，传入数据库策略、模式名、表名和表元数据
  } // 方法结束

  public UpdateQuery.Builder update(String schema, String table, TableMetadata tableMetadata) { // 创建UPDATE查询的Builder对象，用于构建更新语句
    return new UpdateQuery.Builder(rdbEngine, schema, table, tableMetadata); // 返回一个新的UpdateQuery.Builder实例，传入数据库策略、模式名、表名和表元数据
  } // 方法结束

  public DeleteQuery.Builder deleteFrom(String schema, String table, TableMetadata tableMetadata) { // 创建DELETE查询的Builder对象，用于构建删除语句
    return new DeleteQuery.Builder(rdbEngine, schema, table, tableMetadata); // 返回一个新的DeleteQuery.Builder实例，传入数据库策略、模式名、表名和表元数据
  } // 方法结束

  public UpsertQuery.Builder upsertInto(String schema, String table, TableMetadata tableMetadata) { // 创建UPSERT查询的Builder对象，用于构建插入或更新语句
    return new UpsertQuery.Builder(rdbEngine, schema, table, tableMetadata); // 返回一个新的UpsertQuery.Builder实例，传入数据库策略、模式名、表名和表元数据
  } // 方法结束
} // 类结束