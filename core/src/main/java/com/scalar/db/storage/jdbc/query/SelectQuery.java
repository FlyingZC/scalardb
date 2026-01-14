package com.scalar.db.storage.jdbc.query; // 定义JDBC查询构建器的包路径，位于jdbc.query子包下

import com.google.common.collect.ImmutableSet; // 导入Google Guava的不可变集合工具类，用于构建不可变的连接条件集合
import com.scalar.db.api.Scan; // 导入Scan操作接口，用于定义扫描操作的排序参数
import com.scalar.db.api.Selection.Conjunction; // 导入选择操作的连接条件枚举，用于构建WHERE子句中的AND/OR条件
import com.scalar.db.api.TableMetadata; // 导入表元数据接口，包含表的分区键、聚类键、索引等信息
import com.scalar.db.io.Column; // 导入列数据类，用于表示数据库中的列值
import com.scalar.db.io.Key; // 导入键类，用于表示分区键或聚类键
import com.scalar.db.storage.jdbc.RdbEngineStrategy; // 导入关系型数据库引擎策略接口，用于处理不同数据库的SQL方言差异
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs注解，用于抑制特定的静态分析警告
import java.util.Collections; // 导入Java集合工具类，用于创建空集合
import java.util.List; // 导入List接口，用于存储投影列和排序条件
import java.util.Optional; // 导入Optional类，用于可能为空的值的安全包装
import java.util.Set; // 导入Set接口，用于存储连接条件集合

public interface SelectQuery extends Query { // 定义SELECT查询接口，继承自通用Query接口，用于构建和执行SELECT SQL语句

  class Builder { // 定义SELECT查询构建器内部类，使用建造者模式逐步构建复杂的SELECT查询
    final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略实例，用于适配不同数据库的SQL语法特性
    final List<String> projections; // 投影列列表，指定SELECT语句中要查询的列名
    String schema; // 数据库模式名称（schema），用于限定表的作用域
    String table; // 数据库表名称，指定要查询的目标表
    TableMetadata tableMetadata; // 表元数据对象，包含表的分区键、聚类键、列定义、索引等结构信息
    Optional<Key> partitionKey = Optional.empty(); // 分区键对象，用于WHERE子句中的分区键条件，可能为空
    Optional<Key> clusteringKey = Optional.empty(); // 聚类键对象，用于精确查询时的聚类键条件，可能为空
    Optional<Key> commonClusteringKey = Optional.empty(); // 公共聚类键对象，用于范围查询时提取起始和结束聚类键的公共前缀
    Optional<Column<?>> startColumn = Optional.empty(); // 起始列对象，用于范围查询的起始边界值，可能为空
    boolean startInclusive; // 起始边界是否包含的标志，true表示包含起始值（>=），false表示不包含（>）
    Optional<Column<?>> endColumn = Optional.empty(); // 结束列对象，用于范围查询的结束边界值，可能为空
    boolean endInclusive; // 结束边界是否包含的标志，true表示包含结束值（<=），false表示不包含（<）
    List<Scan.Ordering> orderings = Collections.emptyList(); // 排序条件列表，指定查询结果的排序方式（ASC/DESC）
    private int limit; // 查询结果数量限制，用于限制返回的记录数
    boolean isRangeQuery; // 标识是否为范围查询的标志，true表示使用BETWEEN或比较运算符进行范围扫描
    Optional<String> indexedColumn = Optional.empty(); // 索引列名，当使用二级索引进行查询时存储索引列的名称
    boolean isConditionalQuery; // 标识是否为条件查询的标志，true表示WHERE子句包含条件表达式
    boolean isCrossPartitionQuery; // 标识是否为跨分区查询的标志，true表示查询条件不包含分区键，需要全表扫描
    Set<Conjunction> conjunctions = Collections.emptySet(); // 连接条件集合，存储WHERE子句中的AND/OR条件组合

    Builder(RdbEngineStrategy rdbEngine, List<String> projections) { // 构造函数，初始化构建器实例并接收数据库引擎策略和投影列列表
      this.rdbEngine = rdbEngine; // 保存数据库引擎策略实例，用于后续构建特定数据库的SQL语句
      this.projections = projections; // 保存投影列列表，用于生成SELECT子句
    }

    public Builder from(String schema, String table, TableMetadata tableMetadata) { // 设置FROM子句的方法，指定查询的schema、表名和元数据
      this.schema = schema; // 保存schema名称，用于限定表名
      this.table = table; // 保存表名称，指定查询的目标表
      this.tableMetadata = tableMetadata; // 保存表元数据，用于后续验证和构建查询条件
      return this; // 返回构建器实例，支持链式调用
    }

    /*
     * Assumes this is called by get operations
     */
    public Builder where( // 设置WHERE子句的方法（用于GET操作），接收分区键、聚类键和连接条件
        Key partitionKey, Optional<Key> clusteringKey, Set<Conjunction> conjunctions) { // 参数：分区键（必填）、聚类键（可选）、连接条件集合
      isConditionalQuery = true; // 标记为条件查询，表示需要生成WHERE子句
      this.partitionKey = Optional.of(partitionKey); // 保存分区键，用于WHERE子句的分区键条件
      this.clusteringKey = clusteringKey; // 保存聚类键，用于WHERE子句的聚类键精确匹配条件
      this.conjunctions = ImmutableSet.copyOf(conjunctions); // 创建连接条件的不可变副本，用于WHERE子句的附加条件
      setIndexInfoIfUsed(partitionKey); // 检查并设置索引信息，如果使用了二级索引则记录索引列名
      return this; // 返回构建器实例，支持链式调用
    }

    /*
     * Assumes this is called by scan operations
     */
    public Builder where( // 设置WHERE子句的方法（用于SCAN操作），接收分区键、起始/结束聚类键、边界包含标志和连接条件
        Key partitionKey, // 参数：分区键（必填），用于限定查询的分区范围
        Optional<Key> startClusteringKey, // 参数：起始聚类键（可选），用于范围查询的起始边界
        boolean startInclusive, // 参数：起始边界是否包含，true表示>=，false表示>
        Optional<Key> endClusteringKey, // 参数：结束聚类键（可选），用于范围查询的结束边界
        boolean endInclusive, // 参数：结束边界是否包含，true表示<=，false表示<
        Set<Conjunction> conjunctions) { // 参数：连接条件集合，用于WHERE子句的附加条件
      isConditionalQuery = true; // 标记为条件查询，表示需要生成WHERE子句

      this.partitionKey = Optional.of(partitionKey); // 保存分区键，用于WHERE子句的分区键条件

      if (startClusteringKey.isPresent()) { // 如果存在起始聚类键，则提取公共聚类键前缀
        Key.Builder keyBuilder = Key.newBuilder(); // 创建键构建器实例，用于构建公共聚类键
        startClusteringKey // 遍历起始聚类键的所有列，排除最后一列
            .get() // 获取起始聚类键对象
            .getColumns() // 获取起始聚类键的所有列
            .subList(0, startClusteringKey.get().size() - 1) // 提取除最后一列之外的所有列（公共前缀）
            .forEach(keyBuilder::add); // 将公共前缀列添加到键构建器中
        commonClusteringKey = Optional.of(keyBuilder.build()); // 构建并保存公共聚类键
      } else { // 如果不存在起始聚类键，则从结束聚类键中提取公共前缀
        endClusteringKey.ifPresent( // 如果存在结束聚类键，则处理
            values -> { // 使用lambda表达式处理结束聚类键
              Key.Builder keyBuilder = Key.newBuilder(); // 创建键构建器实例
              values.getColumns().subList(0, values.size() - 1).forEach(keyBuilder::add); // 提取除最后一列之外的所有列并添加到构建器
              commonClusteringKey = Optional.of(keyBuilder.build()); // 构建并保存公共聚类键
            });
      }

      if (startClusteringKey.isPresent()) { // 如果存在起始聚类键，则设置起始列和包含标志
        startColumn = // 保存起始列对象，提取起始聚类键的最后一列作为范围查询的起始值
            Optional.of(
                startClusteringKey.get().getColumns().get(startClusteringKey.get().size() - 1)); // 获取起始聚类键的最后一列
        this.startInclusive = startInclusive; // 保存起始边界包含标志
      }

      if (endClusteringKey.isPresent()) { // 如果存在结束聚类键，则设置结束列和包含标志
        endColumn = // 保存结束列对象，提取结束聚类键的最后一列作为范围查询的结束值
            Optional.of(endClusteringKey.get().getColumns().get(endClusteringKey.get().size() - 1)); // 获取结束聚类键的最后一列
        this.endInclusive = endInclusive; // 保存结束边界包含标志
      }

      this.conjunctions = ImmutableSet.copyOf(conjunctions); // 创建连接条件的不可变副本

      isRangeQuery = true; // 标记为范围查询，表示需要生成范围条件（BETWEEN或比较运算符）
      setIndexInfoIfUsed(partitionKey); // 检查并设置索引信息，如果使用了二级索引则记录索引列名

      return this; // 返回构建器实例，支持链式调用
    }

    private void setIndexInfoIfUsed(Key partitionKey) { // 检查并设置索引信息的私有方法，判断是否使用了二级索引
      if (tableMetadata == null) { // 如果表元数据为空，说明未调用from方法初始化
        throw new IllegalStateException("tableMetadata is null"); // 抛出非法状态异常，提示表元数据未初始化
      }

      if (partitionKey.size() > 1) { // 如果分区键包含多个列，则不是使用二级索引
        return; // 直接返回，不设置索引信息
      }

      String column = partitionKey.getColumns().get(0).getName(); // 获取分区键的第一列的列名
      if (!tableMetadata.getSecondaryIndexNames().contains(column)) { // 如果该列不是二级索引列
        return; // 直接返回，不设置索引信息
      }

      indexedColumn = Optional.of(column); // 保存索引列名，表示当前查询使用了二级索引
    }

    /*
     * Assumes this is called by cross-partition scan operations
     */
    public Builder where(Set<Conjunction> conjunctions) { // 设置WHERE子句的方法（用于跨分区SCAN操作），仅接收连接条件
      isCrossPartitionQuery = true; // 标记为跨分区查询，表示查询条件不包含分区键，需要全表扫描
      this.conjunctions = ImmutableSet.copyOf(conjunctions); // 创建连接条件的不可变副本，用于WHERE子句的条件表达式
      return this; // 返回构建器实例，支持链式调用
    }

    @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告，允许暴露可变的外部引用
    public Builder orderBy(List<Scan.Ordering> orderings) { // 设置ORDER BY子句的方法，接收排序条件列表
      this.orderings = orderings; // 保存排序条件列表，用于生成ORDER BY子句
      return this; // 返回构建器实例，支持链式调用
    }

    public Builder limit(int limit) { // 设置LIMIT子句的方法，接收结果数量限制
      this.limit = limit; // 保存限制数量，用于生成LIMIT子句
      return this; // 返回构建器实例，支持链式调用
    }

    public SelectQuery build() { // 构建SELECT查询对象的方法，根据当前构建器的状态创建最终的SelectQuery实例
      if (limit > 0) { // 如果设置了结果数量限制（limit > 0）
        return rdbEngine.buildSelectWithLimitQuery(this, limit); // 使用数据库引擎策略构建带LIMIT的查询，以支持不同数据库的LIMIT语法
      }
      return new SimpleSelectQuery(this); // 否则构建简单的SELECT查询对象
    }
  }
}
