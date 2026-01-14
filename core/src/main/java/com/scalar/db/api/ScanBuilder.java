package com.scalar.db.api;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.scalar.db.api.OperationBuilder.AbacReadTagAttribute;
import com.scalar.db.api.OperationBuilder.All;
import com.scalar.db.api.OperationBuilder.And;
import com.scalar.db.api.OperationBuilder.Attribute;
import com.scalar.db.api.OperationBuilder.Buildable;
import com.scalar.db.api.OperationBuilder.ClearAbacReadTagAttribute;
import com.scalar.db.api.OperationBuilder.ClearAttribute;
import com.scalar.db.api.OperationBuilder.ClearBoundaries;
import com.scalar.db.api.OperationBuilder.ClearConditions;
import com.scalar.db.api.OperationBuilder.ClearNamespace;
import com.scalar.db.api.OperationBuilder.ClearOrderings;
import com.scalar.db.api.OperationBuilder.ClearProjections;
import com.scalar.db.api.OperationBuilder.ClusteringKeyFiltering;
import com.scalar.db.api.OperationBuilder.Consistency;
import com.scalar.db.api.OperationBuilder.IndexKey;
import com.scalar.db.api.OperationBuilder.Limit;
import com.scalar.db.api.OperationBuilder.Or;
import com.scalar.db.api.OperationBuilder.Ordering;
import com.scalar.db.api.OperationBuilder.PartitionKey;
import com.scalar.db.api.OperationBuilder.PartitionKeyBuilder;
import com.scalar.db.api.OperationBuilder.Projection;
import com.scalar.db.api.OperationBuilder.TableBuilder;
import com.scalar.db.api.OperationBuilder.WhereAnd;
import com.scalar.db.api.OperationBuilder.WhereOr;
import com.scalar.db.api.Selection.Conjunction;
import com.scalar.db.common.CoreError;
import com.scalar.db.io.Key;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.Nullable;

public class ScanBuilder extends SelectionBuilder { // 扫描操作构建器类，用于构建Scan/ScanWithIndex/ScanAll等扫描操作对象，采用流式API设计模式，支持从零构建或基于现有Scan对象修改

  public static class Namespace // 命名空间构建阶段类，作为构建链的起点，允许用户指定命名空间
      implements OperationBuilder.Namespace<Table>, // 实现命名空间接口，支持指定命名空间后进入Table阶段
          OperationBuilder.Table<PartitionKeyOrIndexKeyOrAll> { // 实现表接口，支持直接跳过命名空间指定表名

    Namespace() {} // 私有构造函数，防止外部直接实例化，通过ScanBuilder.newScan()创建

    @Override
    public Table namespace(String namespaceName) { // 设置命名空间名称，返回Table构建器以继续指定表名
      checkNotNull(namespaceName); // 检查命名空间参数不为空
      return new Table(namespaceName); // 创建并返回Table构建器实例，携带命名空间信息
    }

    @Override
    public PartitionKeyOrIndexKeyOrAll table(String tableName) { // 直接设置表名（跳过命名空间），返回分区键/索引键/全表扫描选择器
      checkNotNull(tableName); // 检查表名参数不为空
      return new PartitionKeyOrIndexKeyOrAll(null, tableName); // 创建并返回分区键或索引键选择器，命名空间为null
    }
  }

  public static class Table extends TableBuilder<PartitionKeyOrIndexKeyOrAll> { // 表构建阶段类，继承自TableBuilder，用于指定表名并进入下一阶段

    private Table(String namespaceName) { // 私有构造函数，接收命名空间名称
      super(namespaceName); // 调用父类TableBuilder构造函数，初始化命名空间
    }

    @Override
    public PartitionKeyOrIndexKeyOrAll table(String tableName) { // 设置表名，返回分区键/索引键/全表扫描选择器
      checkNotNull(tableName); // 检查表名参数不为空
      return new PartitionKeyOrIndexKeyOrAll(namespace, tableName); // 创建并返回分区键或索引键选择器，携带命名空间和表名
    }
  }

  public static class PartitionKeyOrIndexKeyOrAll // 分区键或索引键或全表扫描选择器类，允许用户选择三种扫描方式之一
      extends PartitionKeyBuilder<BuildableScanWithPartitionKey> // 继承分区键构建器，支持指定分区键
      implements IndexKey<BuildableScanWithIndex>, All<BuildableScanAll> { // 实现索引键接口和全表扫描接口，提供三种扫描方式

    private PartitionKeyOrIndexKeyOrAll(@Nullable String namespace, String table) { // 私有构造函数，接收命名空间和表名
      super(namespace, table); // 调用父类PartitionKeyBuilder构造函数，初始化命名空间和表名
    }

    @Override
    public BuildableScanWithPartitionKey partitionKey(Key partitionKey) { // 指定分区键进行扫描，返回支持where条件的可构建扫描对象
      checkNotNull(partitionKey); // 检查分区键参数不为空
      return new BuildableScanWithPartitionKey(namespaceName, tableName, partitionKey); // 创建并返回带分区键的可构建扫描对象
    }

    @Override
    public BuildableScanWithIndex indexKey(Key indexKey) { // 指定索引键进行扫描，返回支持where条件的可构建索引扫描对象
      checkNotNull(indexKey); // 检查索引键参数不为空
      return new BuildableScanWithIndex(namespaceName, tableName, indexKey); // 创建并返回带索引键的可构建扫描对象
    }

    @Override
    public BuildableScanAll all() { // 选择全表扫描（不指定分区键），返回支持where条件的可构建全表扫描对象
      return new BuildableScanAll(namespaceName, tableName); // 创建并返回可构建全表扫描对象
    }
  }

  public static class BuildableScan extends Buildable<Scan> // 可构建扫描基类，继承自Buildable，实现Scan对象的构建逻辑
      implements ClusteringKeyFiltering<BuildableScan>, // 实现聚类键过滤接口，支持设置聚类键范围
          Ordering<BuildableScan>, // 实现排序接口，支持设置排序规则
          Consistency<BuildableScan>, // 实现一致性接口，支持设置一致性级别
          Projection<BuildableScan>, // 实现投影接口，支持指定返回的列
          Limit<BuildableScan>, // 实现限制接口，支持设置返回结果数量限制
          Attribute<BuildableScan>, // 实现属性接口，支持设置操作属性
          AbacReadTagAttribute<BuildableScan> { // 实现ABAC读标签属性接口，支持设置基于属性的访问控制读标签
    final List<Scan.Ordering> orderings = new ArrayList<>(); // 排序规则列表，存储扫描结果的排序方式
    final List<String> projections = new ArrayList<>(); // 投影列列表，存储需要返回的列名
    @Nullable Key startClusteringKey; // 聚类键起始值，用于设置扫描范围的起始点，可为null表示无限制
    boolean startInclusive; // 起始聚类键是否包含，true表示包含起始值
    @Nullable Key endClusteringKey; // 聚类键结束值，用于设置扫描范围的结束点，可为null表示无限制
    boolean endInclusive; // 结束聚类键是否包含，true表示包含结束值
    int limit = 0; // 结果数量限制，0表示无限制
    @Nullable com.scalar.db.api.Consistency consistency; // 一致性级别，可为null表示使用默认级别
    final Map<String, String> attributes = new HashMap<>(); // 操作属性映射，存储额外的操作元数据

    private BuildableScan(@Nullable String namespace, String table, Key partitionKey) { // 私有构造函数，初始化命名空间、表名和分区键
      super(namespace, table, partitionKey); // 调用父类Buildable构造函数
    }

    private BuildableScan(BuildableScan buildable) { // 拷贝构造函数，用于创建现有BuildableScan的副本
      this(buildable.namespaceName, buildable.tableName, buildable.partitionKey); // 调用主构造函数初始化基本信息
      this.orderings.addAll(buildable.orderings); // 复制排序规则列表
      this.projections.addAll(buildable.projections); // 复制投影列列表
      this.startClusteringKey = buildable.startClusteringKey; // 复制起始聚类键
      this.startInclusive = buildable.startInclusive; // 复制起始包含标志
      this.endClusteringKey = buildable.endClusteringKey; // 复制结束聚类键
      this.endInclusive = buildable.endInclusive; // 复制结束包含标志
      this.limit = buildable.limit; // 复制结果限制
      this.consistency = buildable.consistency; // 复制一致性级别
    }

    @Override
    public BuildableScan projection(String projection) { // 添加单个投影列，返回当前构建器以支持链式调用
      checkNotNull(projection); // 检查投影列参数不为空
      projections.add(projection); // 将投影列添加到列表
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScan projections(Collection<String> projections) { // 批量添加投影列，返回当前构建器以支持链式调用
      checkNotNull(projections); // 检查投影列集合参数不为空
      this.projections.addAll(projections); // 将所有投影列添加到列表
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScan projections(String... projections) { // 使用可变参数添加投影列，返回当前构建器以支持链式调用
      return projections(Arrays.asList(projections)); // 转换为集合后调用批量添加方法
    }

    @Override
    public BuildableScan limit(int limit) { // 设置结果数量限制，返回当前构建器以支持链式调用
      this.limit = limit; // 设置限制值
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScan ordering(Scan.Ordering ordering) { // 添加单个排序规则，返回当前构建器以支持链式调用
      checkNotNull(ordering); // 检查排序规则参数不为空
      orderings.add(ordering); // 将排序规则添加到列表
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScan orderings(Collection<Scan.Ordering> orderings) { // 批量添加排序规则，返回当前构建器以支持链式调用
      checkNotNull(orderings); // 检查排序规则集合参数不为空
      this.orderings.addAll(orderings); // 将所有排序规则添加到列表
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScan orderings(Scan.Ordering... orderings) { // 使用可变参数添加排序规则，返回当前构建器以支持链式调用
      return orderings(Arrays.asList(orderings)); // 转换为集合后调用批量添加方法
    }

    @Override
    public BuildableScan start(Key clusteringKey, boolean inclusive) { // 设置聚类键扫描起始点和是否包含，返回当前构建器以支持链式调用
      checkNotNull(clusteringKey); // 检查聚类键参数不为空
      startClusteringKey = clusteringKey; // 设置起始聚类键
      startInclusive = inclusive; // 设置起始包含标志
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScan end(Key clusteringKey, boolean inclusive) { // 设置聚类键扫描结束点和是否包含，返回当前构建器以支持链式调用
      checkNotNull(clusteringKey); // 检查聚类键参数不为空
      endClusteringKey = clusteringKey; // 设置结束聚类键
      endInclusive = inclusive; // 设置结束包含标志
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScan consistency(com.scalar.db.api.Consistency consistency) { // 设置一致性级别，返回当前构建器以支持链式调用
      checkNotNull(consistency); // 检查一致性级别参数不为空
      this.consistency = consistency; // 设置一致性级别
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScan attribute(String name, String value) { // 添加单个操作属性，返回当前构建器以支持链式调用
      checkNotNull(name); // 检查属性名参数不为空
      checkNotNull(value); // 检查属性值参数不为空
      attributes.put(name, value); // 将属性名值对添加到属性映射
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScan attributes(Map<String, String> attributes) { // 批量添加操作属性，返回当前构建器以支持链式调用
      checkNotNull(attributes); // 检查属性映射参数不为空
      this.attributes.putAll(attributes); // 将所有属性添加到属性映射
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScan readTag(String policyName, String readTag) { // 设置ABAC读标签，用于基于属性的访问控制，返回当前构建器以支持链式调用
      checkNotNull(policyName); // 检查策略名称参数不为空
      checkNotNull(readTag); // 检查读标签参数不为空
      AbacOperationAttributes.setReadTag(attributes, policyName, readTag); // 通过AbacOperationAttributes工具类设置读标签到属性映射
      return this; // 返回当前构建器实例
    }

    @Override
    public Scan build() { // 构建Scan对象，使用空的where条件集合
      return build(ImmutableSet.of()); // 调用内部build方法，传入空的合取条件集合
    }

    private Scan build(ImmutableSet<Conjunction> conjunctions) { // 内部构建Scan对象的私有方法，接收合取条件集合
      return new Scan( // 创建并返回Scan实例
          namespaceName, // 命名空间名称
          tableName, // 表名
          partitionKey, // 分区键
          consistency, // 一致性级别
          ImmutableMap.copyOf(attributes), // 不可变属性映射副本
          projections, // 投影列列表
          conjunctions, // 合取条件集合
          startClusteringKey, // 起始聚类键
          startInclusive, // 起始包含标志
          endClusteringKey, // 结束聚类键
          endInclusive, // 结束包含标志
          orderings, // 排序规则列表
          limit); // 结果数量限制
    }
  }

  public static class BuildableScanWithPartitionKey extends BuildableScan // 带分区键的可构建扫描类，支持where条件构建
      implements OperationBuilder.Where<BuildableScanWithOngoingWhere>, // 实现where接口，支持添加单个条件表达式
          WhereAnd<BuildableScanWithOngoingWhereAnd>, // 实现whereAnd接口，支持添加OR条件集合的AND条件
          WhereOr<BuildableScanWithOngoingWhereOr> { // 实现whereOr接口，支持添加AND条件集合的OR条件

    private BuildableScanWithPartitionKey( // 私有构造函数，初始化命名空间、表名和分区键
        @Nullable String namespace, String table, Key partitionKey) { // 接收命名空间、表名和分区键参数
      super(namespace, table, partitionKey); // 调用父类BuildableScan构造函数
    }

    @Override
    public BuildableScanWithPartitionKey start(Key clusteringKey, boolean inclusive) { // 设置聚类键扫描起始点，返回当前构建器以支持链式调用
      super.start(clusteringKey, inclusive); // 调用父类start方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithPartitionKey end(Key clusteringKey, boolean inclusive) { // 设置聚类键扫描结束点，返回当前构建器以支持链式调用
      super.end(clusteringKey, inclusive); // 调用父类end方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithPartitionKey start(Key clusteringKey) { // 设置聚类键扫描起始点（默认包含），返回当前构建器以支持链式调用
      super.start(clusteringKey); // 调用父类start方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithPartitionKey end(Key clusteringKey) { // 设置聚类键扫描结束点（默认包含），返回当前构建器以支持链式调用
      super.end(clusteringKey); // 调用父类end方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithPartitionKey projection(String projection) { // 添加单个投影列，返回当前构建器以支持链式调用
      super.projection(projection); // 调用父类projection方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithPartitionKey projections(Collection<String> projections) { // 批量添加投影列，返回当前构建器以支持链式调用
      super.projections(projections); // 调用父类projections方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithPartitionKey projections(String... projections) { // 使用可变参数添加投影列，返回当前构建器以支持链式调用
      return projections(Arrays.asList(projections)); // 转换为集合后调用父类projections方法
    }

    @Override
    public BuildableScanWithPartitionKey ordering(Scan.Ordering ordering) { // 添加单个排序规则，返回当前构建器以支持链式调用
      super.ordering(ordering); // 调用父类ordering方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithPartitionKey orderings(Collection<Scan.Ordering> orderings) { // 批量添加排序规则，返回当前构建器以支持链式调用
      super.orderings(orderings); // 调用父类orderings方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithPartitionKey orderings(Scan.Ordering... orderings) { // 使用可变参数添加排序规则，返回当前构建器以支持链式调用
      return orderings(Arrays.asList(orderings)); // 转换为集合后调用父类orderings方法
    }

    @Override
    public BuildableScanWithPartitionKey limit(int limit) { // 设置结果数量限制，返回当前构建器以支持链式调用
      super.limit(limit); // 调用父类limit方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithPartitionKey consistency(com.scalar.db.api.Consistency consistency) { // 设置一致性级别，返回当前构建器以支持链式调用
      super.consistency(consistency); // 调用父类consistency方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithPartitionKey attribute(String name, String value) { // 添加单个操作属性，返回当前构建器以支持链式调用
      super.attribute(name, value); // 调用父类attribute方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithPartitionKey attributes(Map<String, String> attributes) { // 批量添加操作属性，返回当前构建器以支持链式调用
      super.attributes(attributes); // 调用父类attributes方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScan readTag(String policyName, String readTag) { // 设置ABAC读标签，返回当前构建器以支持链式调用
      super.readTag(policyName, readTag); // 调用父类readTag方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithOngoingWhere where(ConditionalExpression condition) { // 添加where条件，返回支持继续添加AND/OR条件的构建器
      checkNotNull(condition); // 检查条件表达式参数不为空
      return new BuildableScanWithOngoingWhere(this, condition); // 创建并返回支持继续添加条件的构建器
    }

    @Override
    public BuildableScanWithOngoingWhereAnd where(OrConditionSet orConditionSet) { // 添加where条件（OR条件集合），返回支持继续添加AND条件的构建器
      checkNotNull(orConditionSet); // 检查OR条件集合参数不为空
      return new BuildableScanWithOngoingWhereAnd(this, orConditionSet); // 创建并返回支持继续添加AND条件的构建器
    }

    @Override
    public BuildableScanWithOngoingWhereOr where(AndConditionSet andConditionSet) { // 添加where条件（AND条件集合），返回支持继续添加OR条件的构建器
      checkNotNull(andConditionSet); // 检查AND条件集合参数不为空
      return new BuildableScanWithOngoingWhereOr(this, andConditionSet); // 创建并返回支持继续添加OR条件的构建器
    }

    @Override
    public BuildableScanWithOngoingWhereAnd whereAnd(Set<OrConditionSet> orConditionSets) { // 批量添加where条件（多个OR条件集合的AND），返回支持继续添加AND条件的构建器
      checkNotNull(orConditionSets); // 检查OR条件集合集合参数不为空
      return new BuildableScanWithOngoingWhereAnd(this, orConditionSets); // 创建并返回支持继续添加AND条件的构建器
    }

    @Override
    public BuildableScanWithOngoingWhereOr whereOr(Set<AndConditionSet> andConditionSets) { // 批量添加where条件（多个AND条件集合的OR），返回支持继续添加OR条件的构建器
      checkNotNull(andConditionSets); // 检查AND条件集合集合参数不为空
      return new BuildableScanWithOngoingWhereOr(this, andConditionSets); // 创建并返回支持继续添加OR条件的构建器
    }
  }

  public static class BuildableScanWithOngoingWhere extends BuildableScanWithWhere // 支持继续添加AND/OR条件的构建器类
      implements And<BuildableScanWithOngoingWhereAnd>, Or<BuildableScanWithOngoingWhereOr> { // 实现AND和OR接口，支持继续添加条件

    private BuildableScanWithOngoingWhere( // 私有构造函数，接收基础构建器和初始条件
        BuildableScan buildable, ConditionalExpression condition) { // 接收BuildableScan和条件表达式
      super(buildable, condition); // 调用父类BuildableScanWithWhere构造函数
    }

    @Override
    public BuildableScanWithOngoingWhereAnd and(ConditionalExpression condition) { // 添加AND条件，返回支持继续添加AND条件的构建器
      checkNotNull(condition); // 检查条件表达式参数不为空
      where.and(condition); // 将条件添加到where对象的AND条件集合
      return new BuildableScanWithOngoingWhereAnd(this); // 创建并返回支持继续添加AND条件的构建器
    }

    @Override
    public BuildableScanWithOngoingWhereAnd and(OrConditionSet orConditionSet) { // 添加AND条件（OR条件集合），返回支持继续添加AND条件的构建器
      checkNotNull(orConditionSet); // 检查OR条件集合参数不为空
      where.and(orConditionSet); // 将OR条件集合添加到where对象的AND条件集合
      return new BuildableScanWithOngoingWhereAnd(this); // 创建并返回支持继续添加AND条件的构建器
    }

    @Override
    public BuildableScanWithOngoingWhereOr or(ConditionalExpression condition) { // 添加OR条件，返回支持继续添加OR条件的构建器
      checkNotNull(condition); // 检查条件表达式参数不为空
      where.or(condition); // 将条件添加到where对象的OR条件集合
      return new BuildableScanWithOngoingWhereOr(this); // 创建并返回支持继续添加OR条件的构建器
    }

    @Override
    public BuildableScanWithOngoingWhereOr or(AndConditionSet andConditionSet) { // 添加OR条件（AND条件集合），返回支持继续添加OR条件的构建器
      checkNotNull(andConditionSet); // 检查AND条件集合参数不为空
      where.or(andConditionSet); // 将AND条件集合添加到where对象的OR条件集合
      return new BuildableScanWithOngoingWhereOr(this); // 创建并返回支持继续添加OR条件的构建器
    }
  }

  public static class BuildableScanWithOngoingWhereAnd extends BuildableScanWithWhere // 仅支持继续添加AND条件的构建器类
      implements And<BuildableScanWithOngoingWhereAnd> { // 实现AND接口，仅支持继续添加AND条件

    private BuildableScanWithOngoingWhereAnd(BuildableScanWithOngoingWhere buildable) { // 私有构造函数，从BuildableScanWithOngoingWhere转换
      super(buildable); // 调用父类构造函数，复制where对象
    }

    private BuildableScanWithOngoingWhereAnd( // 私有构造函数，从BuildableScan创建并添加OR条件集合
        BuildableScan buildable, OrConditionSet orConditionSet) { // 接收BuildableScan和OR条件集合
      super(buildable); // 调用父类构造函数
      where.and(orConditionSet); // 将OR条件集合添加到where对象的AND条件集合
    }

    private BuildableScanWithOngoingWhereAnd( // 私有构造函数，从BuildableScan创建并批量添加OR条件集合
        BuildableScan buildable, Set<OrConditionSet> orConditionSets) { // 接收BuildableScan和OR条件集合集合
      super(buildable); // 调用父类构造函数
      where.and(orConditionSets); // 将所有OR条件集合添加到where对象的AND条件集合
    }

    @Override
    public BuildableScanWithOngoingWhereAnd and(ConditionalExpression condition) { // 添加AND条件，返回当前构建器以支持链式调用
      checkNotNull(condition); // 检查条件表达式参数不为空
      where.and(condition); // 将条件添加到where对象的AND条件集合
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithOngoingWhereAnd and(OrConditionSet orConditionSet) { // 添加AND条件（OR条件集合），返回当前构建器以支持链式调用
      checkNotNull(orConditionSet); // 检查OR条件集合参数不为空
      where.and(orConditionSet); // 将OR条件集合添加到where对象的AND条件集合
      return this; // 返回当前构建器实例
    }
  }

  public static class BuildableScanWithOngoingWhereOr extends BuildableScanWithWhere // 仅支持继续添加OR条件的构建器类
      implements Or<BuildableScanWithOngoingWhereOr> { // 实现OR接口，仅支持继续添加OR条件

    private BuildableScanWithOngoingWhereOr(BuildableScanWithOngoingWhere buildable) { // 私有构造函数，从BuildableScanWithOngoingWhere转换
      super(buildable); // 调用父类构造函数，复制where对象
    }

    private BuildableScanWithOngoingWhereOr( // 私有构造函数，从BuildableScan创建并添加AND条件集合
        BuildableScan buildable, AndConditionSet andConditionSet) { // 接收BuildableScan和AND条件集合
      super(buildable); // 调用父类构造函数
      where.or(andConditionSet); // 将AND条件集合添加到where对象的OR条件集合
    }

    private BuildableScanWithOngoingWhereOr( // 私有构造函数，从BuildableScan创建并批量添加AND条件集合
        BuildableScan buildable, Set<AndConditionSet> andConditionSets) { // 接收BuildableScan和AND条件集合集合
      super(buildable); // 调用父类构造函数
      where.or(andConditionSets); // 将所有AND条件集合添加到where对象的OR条件集合
    }

    @Override
    public BuildableScanWithOngoingWhereOr or(ConditionalExpression condition) { // 添加OR条件，返回当前构建器以支持链式调用
      checkNotNull(condition); // 检查条件表达式参数不为空
      where.or(condition); // 将条件添加到where对象的OR条件集合
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithOngoingWhereOr or(AndConditionSet andConditionSet) { // 添加OR条件（AND条件集合），返回当前构建器以支持链式调用
      checkNotNull(andConditionSet); // 检查AND条件集合参数不为空
      where.or(andConditionSet); // 将AND条件集合添加到where对象的OR条件集合
      return this; // 返回当前构建器实例
    }
  }

  public static class BuildableScanWithWhere extends BuildableScan { // 带where条件的可构建扫描基类，封装where对象

    final Where where; // where对象，用于管理条件表达式的AND/OR逻辑

    private BuildableScanWithWhere(BuildableScan buildable) { // 私有构造函数，从BuildableScan创建（无初始条件）
      this(buildable, null); // 调用主构造函数，传入null作为初始条件
    }

    private BuildableScanWithWhere( // 私有构造函数，从BuildableScan创建并设置初始条件
        BuildableScan buildable, @Nullable ConditionalExpression condition) { // 接收BuildableScan和可选的条件表达式
      super(buildable); // 调用父类构造函数，复制所有字段
      this.where = new Where(condition); // 创建where对象，传入初始条件
    }

    private BuildableScanWithWhere(BuildableScanWithOngoingWhere buildable) { // 私有构造函数，从BuildableScanWithOngoingWhere转换
      super(buildable); // 调用父类构造函数，复制所有字段
      this.where = buildable.where; // 引用传入构建器的where对象
    }

    @Override
    public Scan build() { // 构建Scan对象，使用where对象中的条件
      return super.build(getConjunctions(where)); // 调用父类build方法，传入从where对象提取的合取条件集合
    }
  }

  public static class BuildableScanWithIndex // 带索引键的可构建扫描类，用于通过索引进行扫描
      implements Consistency<BuildableScanWithIndex>, // 实现一致性接口，支持设置一致性级别
          Projection<BuildableScanWithIndex>, // 实现投影接口，支持指定返回的列
          OperationBuilder.Where<BuildableScanWithIndexOngoingWhere>, // 实现where接口，支持添加条件
          WhereAnd<BuildableScanWithIndexOngoingWhereAnd>, // 实现whereAnd接口，支持添加OR条件集合的AND条件
          WhereOr<BuildableScanWithIndexOngoingWhereOr>, // 实现whereOr接口，支持添加AND条件集合的OR条件
          Limit<BuildableScanWithIndex>, // 实现限制接口，支持设置返回结果数量限制
          Attribute<BuildableScanWithIndex>, // 实现属性接口，支持设置操作属性
          AbacReadTagAttribute<BuildableScanWithIndex> { // 实现ABAC读标签属性接口，支持设置基于属性的访问控制读标签
    @Nullable private final String namespaceName; // 命名空间名称，可为null
    private final String tableName; // 表名
    private final Key indexKey; // 索引键，用于通过索引进行扫描
    private final List<String> projections = new ArrayList<>(); // 投影列列表，存储需要返回的列名
    private int limit = 0; // 结果数量限制，0表示无限制
    @Nullable private com.scalar.db.api.Consistency consistency; // 一致性级别，可为null表示使用默认级别
    private final Map<String, String> attributes = new HashMap<>(); // 操作属性映射，存储额外的操作元数据

    private BuildableScanWithIndex(@Nullable String namespaceName, String tableName, Key indexKey) { // 私有构造函数，初始化命名空间、表名和索引键
      this.namespaceName = namespaceName; // 设置命名空间名称
      this.tableName = tableName; // 设置表名
      this.indexKey = indexKey; // 设置索引键
    }

    @Override
    public BuildableScanWithIndex projection(String projection) { // 添加单个投影列，返回当前构建器以支持链式调用
      checkNotNull(projection); // 检查投影列参数不为空
      projections.add(projection); // 将投影列添加到列表
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithIndex projections(Collection<String> projections) { // 批量添加投影列，返回当前构建器以支持链式调用
      checkNotNull(projections); // 检查投影列集合参数不为空
      this.projections.addAll(projections); // 将所有投影列添加到列表
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithIndex projections(String... projections) { // 使用可变参数添加投影列，返回当前构建器以支持链式调用
      return projections(Arrays.asList(projections)); // 转换为集合后调用批量添加方法
    }

    @Override
    public BuildableScanWithIndex limit(int limit) { // 设置结果数量限制，返回当前构建器以支持链式调用
      this.limit = limit; // 设置限制值
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithIndex consistency(com.scalar.db.api.Consistency consistency) { // 设置一致性级别，返回当前构建器以支持链式调用
      checkNotNull(consistency); // 检查一致性级别参数不为空
      this.consistency = consistency; // 设置一致性级别
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithIndex attribute(String name, String value) { // 添加单个操作属性，返回当前构建器以支持链式调用
      checkNotNull(name); // 检查属性名参数不为空
      checkNotNull(value); // 检查属性值参数不为空
      attributes.put(name, value); // 将属性名值对添加到属性映射
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithIndex attributes(Map<String, String> attributes) { // 批量添加操作属性，返回当前构建器以支持链式调用
      checkNotNull(attributes); // 检查属性映射参数不为空
      this.attributes.putAll(attributes); // 将所有属性添加到属性映射
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithIndex readTag(String policyName, String readTag) { // 设置ABAC读标签，用于基于属性的访问控制，返回当前构建器以支持链式调用
      checkNotNull(policyName); // 检查策略名称参数不为空
      checkNotNull(readTag); // 检查读标签参数不为空
      AbacOperationAttributes.setReadTag(attributes, policyName, readTag); // 通过AbacOperationAttributes工具类设置读标签到属性映射
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithIndexOngoingWhere where(ConditionalExpression condition) { // 添加where条件，返回支持继续添加AND/OR条件的构建器
      checkNotNull(condition); // 检查条件表达式参数不为空
      return new BuildableScanWithIndexOngoingWhere(this, condition); // 创建并返回支持继续添加条件的构建器
    }

    @Override
    public BuildableScanWithIndexOngoingWhereAnd where(OrConditionSet orConditionSet) { // 添加where条件（OR条件集合），返回支持继续添加AND条件的构建器
      checkNotNull(orConditionSet); // 检查OR条件集合参数不为空
      return new BuildableScanWithIndexOngoingWhereAnd(this, orConditionSet); // 创建并返回支持继续添加AND条件的构建器
    }

    @Override
    public BuildableScanWithIndexOngoingWhereOr where(AndConditionSet andConditionSet) { // 添加where条件（AND条件集合），返回支持继续添加OR条件的构建器
      checkNotNull(andConditionSet); // 检查AND条件集合参数不为空
      return new BuildableScanWithIndexOngoingWhereOr(this, andConditionSet); // 创建并返回支持继续添加OR条件的构建器
    }

    @Override
    public BuildableScanWithIndexOngoingWhereAnd whereAnd(Set<OrConditionSet> orConditionSets) { // 批量添加where条件（多个OR条件集合的AND），返回支持继续添加AND条件的构建器
      checkNotNull(orConditionSets); // 检查OR条件集合集合参数不为空
      return new BuildableScanWithIndexOngoingWhereAnd(this, orConditionSets); // 创建并返回支持继续添加AND条件的构建器
    }

    @Override
    public BuildableScanWithIndexOngoingWhereOr whereOr(Set<AndConditionSet> andConditionSets) { // 批量添加where条件（多个AND条件集合的OR），返回支持继续添加OR条件的构建器
      checkNotNull(andConditionSets); // 检查AND条件集合集合参数不为空
      return new BuildableScanWithIndexOngoingWhereOr(this, andConditionSets); // 创建并返回支持继续添加OR条件的构建器
    }

    public Scan build() { // 构建ScanWithIndex对象，使用空的where条件集合
      return build(ImmutableSet.of()); // 调用内部build方法，传入空的合取条件集合
    }

    private Scan build(ImmutableSet<Conjunction> conjunctions) { // 内部构建ScanWithIndex对象的私有方法，接收合取条件集合
      return new ScanWithIndex( // 创建并返回ScanWithIndex实例
          namespaceName, // 命名空间名称
          tableName, // 表名
          indexKey, // 索引键
          consistency, // 一致性级别
          ImmutableMap.copyOf(attributes), // 不可变属性映射副本
          projections, // 投影列列表
          conjunctions, // 合取条件集合
          limit); // 结果数量限制
    }
  }

  public static class BuildableScanWithIndexOngoingWhere extends BuildableScanWithIndexWhere // 支持继续添加AND/OR条件的索引扫描构建器类
      implements And<BuildableScanWithIndexOngoingWhereAnd>, // 实现AND接口，支持继续添加AND条件
          Or<BuildableScanWithIndexOngoingWhereOr> { // 实现OR接口，支持继续添加OR条件

    private BuildableScanWithIndexOngoingWhere( // 私有构造函数，接收基础构建器和初始条件
        BuildableScanWithIndex buildable, ConditionalExpression condition) { // 接收BuildableScanWithIndex和条件表达式
      super(buildable, condition); // 调用父类BuildableScanWithIndexWhere构造函数
    }

    @Override
    public BuildableScanWithIndexOngoingWhereAnd and(ConditionalExpression condition) { // 添加AND条件，返回支持继续添加AND条件的构建器
      checkNotNull(condition); // 检查条件表达式参数不为空
      where.and(condition); // 将条件添加到where对象的AND条件集合
      return new BuildableScanWithIndexOngoingWhereAnd(this); // 创建并返回支持继续添加AND条件的构建器
    }

    @Override
    public BuildableScanWithIndexOngoingWhereAnd and(OrConditionSet orConditionSet) { // 添加AND条件（OR条件集合），返回支持继续添加AND条件的构建器
      checkNotNull(orConditionSet); // 检查OR条件集合参数不为空
      where.and(orConditionSet); // 将OR条件集合添加到where对象的AND条件集合
      return new BuildableScanWithIndexOngoingWhereAnd(this); // 创建并返回支持继续添加AND条件的构建器
    }

    @Override
    public BuildableScanWithIndexOngoingWhereOr or(ConditionalExpression condition) { // 添加OR条件，返回支持继续添加OR条件的构建器
      checkNotNull(condition); // 检查条件表达式参数不为空
      where.or(condition); // 将条件添加到where对象的OR条件集合
      return new BuildableScanWithIndexOngoingWhereOr(this); // 创建并返回支持继续添加OR条件的构建器
    }

    @Override
    public BuildableScanWithIndexOngoingWhereOr or(AndConditionSet andConditionSet) { // 添加OR条件（AND条件集合），返回支持继续添加OR条件的构建器
      checkNotNull(andConditionSet); // 检查AND条件集合参数不为空
      where.or(andConditionSet); // 将AND条件集合添加到where对象的OR条件集合
      return new BuildableScanWithIndexOngoingWhereOr(this); // 创建并返回支持继续添加OR条件的构建器
    }
  }

  public static class BuildableScanWithIndexOngoingWhereAnd extends BuildableScanWithIndexWhere // 仅支持继续添加AND条件的索引扫描构建器类
      implements And<BuildableScanWithIndexOngoingWhereAnd> { // 实现AND接口，仅支持继续添加AND条件

    private BuildableScanWithIndexOngoingWhereAnd(BuildableScanWithIndexOngoingWhere buildable) { // 私有构造函数，从BuildableScanWithIndexOngoingWhere转换
      super(buildable); // 调用父类构造函数，复制where对象
    }

    private BuildableScanWithIndexOngoingWhereAnd( // 私有构造函数，从BuildableScanWithIndex创建并添加OR条件集合
        BuildableScanWithIndex buildable, OrConditionSet orConditionSet) { // 接收BuildableScanWithIndex和OR条件集合
      super(buildable); // 调用父类构造函数
      where.and(orConditionSet); // 将OR条件集合添加到where对象的AND条件集合
    }

    private BuildableScanWithIndexOngoingWhereAnd( // 私有构造函数，从BuildableScanWithIndex创建并批量添加OR条件集合
        BuildableScanWithIndex buildable, Set<OrConditionSet> orConditionSets) { // 接收BuildableScanWithIndex和OR条件集合集合
      super(buildable); // 调用父类构造函数
      where.and(orConditionSets); // 将所有OR条件集合添加到where对象的AND条件集合
    }

    @Override
    public BuildableScanWithIndexOngoingWhereAnd and(ConditionalExpression condition) { // 添加AND条件，返回当前构建器以支持链式调用
      checkNotNull(condition); // 检查条件表达式参数不为空
      where.and(condition); // 将条件添加到where对象的AND条件集合
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithIndexOngoingWhereAnd and(OrConditionSet orConditionSet) { // 添加AND条件（OR条件集合），返回当前构建器以支持链式调用
      checkNotNull(orConditionSet); // 检查OR条件集合参数不为空
      where.and(orConditionSet); // 将OR条件集合添加到where对象的AND条件集合
      return this; // 返回当前构建器实例
    }
  }

  public static class BuildableScanWithIndexOngoingWhereOr extends BuildableScanWithIndexWhere // 仅支持继续添加OR条件的索引扫描构建器类
      implements Or<BuildableScanWithIndexOngoingWhereOr> { // 实现OR接口，仅支持继续添加OR条件

    private BuildableScanWithIndexOngoingWhereOr(BuildableScanWithIndexOngoingWhere buildable) { // 私有构造函数，从BuildableScanWithIndexOngoingWhere转换
      super(buildable); // 调用父类构造函数，复制where对象
    }

    private BuildableScanWithIndexOngoingWhereOr( // 私有构造函数，从BuildableScanWithIndex创建并添加AND条件集合
        BuildableScanWithIndex buildable, AndConditionSet andConditionSet) { // 接收BuildableScanWithIndex和AND条件集合
      super(buildable); // 调用父类构造函数
      where.or(andConditionSet); // 将AND条件集合添加到where对象的OR条件集合
    }

    private BuildableScanWithIndexOngoingWhereOr( // 私有构造函数，从BuildableScanWithIndex创建并批量添加AND条件集合
        BuildableScanWithIndex buildable, Set<AndConditionSet> andConditionSets) { // 接收BuildableScanWithIndex和AND条件集合集合
      super(buildable); // 调用父类构造函数
      where.or(andConditionSets); // 将所有AND条件集合添加到where对象的OR条件集合
    }

    @Override
    public BuildableScanWithIndexOngoingWhereOr or(ConditionalExpression condition) { // 添加OR条件，返回当前构建器以支持链式调用
      checkNotNull(condition); // 检查条件表达式参数不为空
      where.or(condition); // 将条件添加到where对象的OR条件集合
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithIndexOngoingWhereOr or(AndConditionSet andConditionSet) { // 添加OR条件（AND条件集合），返回当前构建器以支持链式调用
      checkNotNull(andConditionSet); // 检查AND条件集合参数不为空
      where.or(andConditionSet); // 将AND条件集合添加到where对象的OR条件集合
      return this; // 返回当前构建器实例
    }
  }

  public static class BuildableScanWithIndexWhere // 带where条件的索引扫描构建器基类
      implements Consistency<BuildableScanWithIndexWhere>, // 实现一致性接口，支持设置一致性级别
          Projection<BuildableScanWithIndexWhere>, // 实现投影接口，支持指定返回的列
          Limit<BuildableScanWithIndexWhere>, // 实现限制接口，支持设置返回结果数量限制
          Attribute<BuildableScanWithIndexWhere>, // 实现属性接口，支持设置操作属性
          AbacReadTagAttribute<BuildableScanWithIndexWhere> { // 实现ABAC读标签属性接口，支持设置基于属性的访问控制读标签

    BuildableScanWithIndex buildableScanWithIndex; // 索引扫描构建器引用，用于代理调用其方法
    final Where where; // where对象，用于管理条件表达式的AND/OR逻辑

    private BuildableScanWithIndexWhere(BuildableScanWithIndex buildable) { // 私有构造函数，从BuildableScanWithIndex创建（无初始条件）
      this(buildable, null); // 调用主构造函数，传入null作为初始条件
    }

    private BuildableScanWithIndexWhere( // 私有构造函数，从BuildableScanWithIndex创建并设置初始条件
        BuildableScanWithIndex buildable, @Nullable ConditionalExpression condition) { // 接收BuildableScanWithIndex和可选的条件表达式
      this.buildableScanWithIndex = buildable; // 设置索引扫描构建器引用
      this.where = new Where(condition); // 创建where对象，传入初始条件
    }

    private BuildableScanWithIndexWhere(BuildableScanWithIndexOngoingWhere buildable) { // 私有构造函数，从BuildableScanWithIndexOngoingWhere转换
      this.buildableScanWithIndex = buildable.buildableScanWithIndex; // 引用传入构建器的buildableScanWithIndex
      this.where = buildable.where; // 引用传入构建器的where对象
    }

    @Override
    public BuildableScanWithIndexWhere projection(String projection) { // 添加单个投影列，返回当前构建器以支持链式调用
      buildableScanWithIndex = buildableScanWithIndex.projections(projection); // 代理调用buildableScanWithIndex的projections方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithIndexWhere projections(Collection<String> projections) { // 批量添加投影列，返回当前构建器以支持链式调用
      buildableScanWithIndex = buildableScanWithIndex.projections(projections); // 代理调用buildableScanWithIndex的projections方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithIndexWhere projections(String... projections) { // 使用可变参数添加投影列，返回当前构建器以支持链式调用
      return projections(Arrays.asList(projections)); // 转换为集合后调用projections方法
    }

    @Override
    public BuildableScanWithIndexWhere limit(int limit) { // 设置结果数量限制，返回当前构建器以支持链式调用
      buildableScanWithIndex = buildableScanWithIndex.limit(limit); // 代理调用buildableScanWithIndex的limit方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithIndexWhere consistency(com.scalar.db.api.Consistency consistency) { // 设置一致性级别，返回当前构建器以支持链式调用
      buildableScanWithIndex = buildableScanWithIndex.consistency(consistency); // 代理调用buildableScanWithIndex的consistency方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithIndexWhere attribute(String name, String value) { // 添加单个操作属性，返回当前构建器以支持链式调用
      buildableScanWithIndex = buildableScanWithIndex.attribute(name, value); // 代理调用buildableScanWithIndex的attribute方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithIndexWhere attributes(Map<String, String> attributes) { // 批量添加操作属性，返回当前构建器以支持链式调用
      buildableScanWithIndex = buildableScanWithIndex.attributes(attributes); // 代理调用buildableScanWithIndex的attributes方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanWithIndexWhere readTag(String policyName, String readTag) { // 设置ABAC读标签，返回当前构建器以支持链式调用
      buildableScanWithIndex = buildableScanWithIndex.readTag(policyName, readTag); // 代理调用buildableScanWithIndex的readTag方法
      return this; // 返回当前构建器实例
    }

    public Scan build() { // 构建ScanWithIndex对象，使用where对象中的条件
      return buildableScanWithIndex.build(getConjunctions(where)); // 代理调用buildableScanWithIndex的build方法，传入从where对象提取的合取条件集合
    }
  }

  public static class BuildableScanAll // 全表扫描构建器类，用于扫描表中的所有记录
      implements Ordering<BuildableScanAll>, // 实现排序接口，支持设置排序规则
          Consistency<BuildableScanAll>, // 实现一致性接口，支持设置一致性级别
          Projection<BuildableScanAll>, // 实现投影接口，支持指定返回的列
          OperationBuilder.Where<BuildableScanAllWithOngoingWhere>, // 实现where接口，支持添加条件
          WhereAnd<BuildableScanAllWithOngoingWhereAnd>, // 实现whereAnd接口，支持添加OR条件集合的AND条件
          WhereOr<BuildableScanAllWithOngoingWhereOr>, // 实现whereOr接口，支持添加AND条件集合的OR条件
          Limit<BuildableScanAll>, // 实现限制接口，支持设置返回结果数量限制
          Attribute<BuildableScanAll>, // 实现属性接口，支持设置操作属性
          AbacReadTagAttribute<BuildableScanAll> { // 实现ABAC读标签属性接口，支持设置基于属性的访问控制读标签
    private final String namespaceName; // 命名空间名称
    private final String tableName; // 表名
    private final List<Scan.Ordering> orderings = new ArrayList<>(); // 排序规则列表，存储扫描结果的排序方式
    private final List<String> projections = new ArrayList<>(); // 投影列列表，存储需要返回的列名
    private int limit = 0; // 结果数量限制，0表示无限制
    @Nullable private com.scalar.db.api.Consistency consistency; // 一致性级别，可为null表示使用默认级别
    private final Map<String, String> attributes = new HashMap<>(); // 操作属性映射，存储额外的操作元数据

    private BuildableScanAll(String namespaceName, String tableName) { // 私有构造函数，初始化命名空间和表名
      this.namespaceName = namespaceName; // 设置命名空间名称
      this.tableName = tableName; // 设置表名
    }

    @Override
    public BuildableScanAll projection(String projection) { // 添加单个投影列，返回当前构建器以支持链式调用
      checkNotNull(projection); // 检查投影列参数不为空
      projections.add(projection); // 将投影列添加到列表
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanAll projections(Collection<String> projections) { // 批量添加投影列，返回当前构建器以支持链式调用
      checkNotNull(projections); // 检查投影列集合参数不为空
      this.projections.addAll(projections); // 将所有投影列添加到列表
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanAll projections(String... projections) { // 使用可变参数添加投影列，返回当前构建器以支持链式调用
      return projections(Arrays.asList(projections)); // 转换为集合后调用批量添加方法
    }

    @Override
    public BuildableScanAll limit(int limit) { // 设置结果数量限制，返回当前构建器以支持链式调用
      this.limit = limit; // 设置限制值
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanAll ordering(Scan.Ordering ordering) { // 添加单个排序规则，返回当前构建器以支持链式调用
      checkNotNull(ordering); // 检查排序规则参数不为空
      orderings.add(ordering); // 将排序规则添加到列表
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanAll orderings(Collection<Scan.Ordering> orderings) { // 批量添加排序规则，返回当前构建器以支持链式调用
      checkNotNull(orderings); // 检查排序规则集合参数不为空
      this.orderings.addAll(orderings); // 将所有排序规则添加到列表
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanAll orderings(Scan.Ordering... orderings) { // 使用可变参数添加排序规则，返回当前构建器以支持链式调用
      return orderings(Arrays.asList(orderings)); // 转换为集合后调用批量添加方法
    }

    @Override
    public BuildableScanAll consistency(com.scalar.db.api.Consistency consistency) { // 设置一致性级别，返回当前构建器以支持链式调用
      checkNotNull(consistency); // 检查一致性级别参数不为空
      this.consistency = consistency; // 设置一致性级别
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanAll attribute(String name, String value) { // 添加单个操作属性，返回当前构建器以支持链式调用
      checkNotNull(name); // 检查属性名参数不为空
      checkNotNull(value); // 检查属性值参数不为空
      attributes.put(name, value); // 将属性名值对添加到属性映射
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanAll attributes(Map<String, String> attributes) { // 批量添加操作属性，返回当前构建器以支持链式调用
      checkNotNull(attributes); // 检查属性映射参数不为空
      this.attributes.putAll(attributes); // 将所有属性添加到属性映射
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanAll readTag(String policyName, String readTag) { // 设置ABAC读标签，用于基于属性的访问控制，返回当前构建器以支持链式调用
      checkNotNull(policyName); // 检查策略名称参数不为空
      checkNotNull(readTag); // 检查读标签参数不为空
      AbacOperationAttributes.setReadTag(attributes, policyName, readTag); // 通过AbacOperationAttributes工具类设置读标签到属性映射
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanAllWithOngoingWhere where(ConditionalExpression condition) { // 添加where条件，返回支持继续添加AND/OR条件的构建器
      checkNotNull(condition); // 检查条件表达式参数不为空
      return new BuildableScanAllWithOngoingWhere(this, condition); // 创建并返回支持继续添加条件的构建器
    }

    @Override
    public BuildableScanAllWithOngoingWhereAnd where(OrConditionSet orConditionSet) { // 添加where条件（OR条件集合），返回支持继续添加AND条件的构建器
      checkNotNull(orConditionSet); // 检查OR条件集合参数不为空
      return new BuildableScanAllWithOngoingWhereAnd(this, orConditionSet); // 创建并返回支持继续添加AND条件的构建器
    }

    @Override
    public BuildableScanAllWithOngoingWhereOr where(AndConditionSet andConditionSet) { // 添加where条件（AND条件集合），返回支持继续添加OR条件的构建器
      checkNotNull(andConditionSet); // 检查AND条件集合参数不为空
      return new BuildableScanAllWithOngoingWhereOr(this, andConditionSet); // 创建并返回支持继续添加OR条件的构建器
    }

    @Override
    public BuildableScanAllWithOngoingWhereAnd whereAnd(Set<OrConditionSet> orConditionSets) { // 批量添加where条件（多个OR条件集合的AND），返回支持继续添加AND条件的构建器
      checkNotNull(orConditionSets); // 检查OR条件集合集合参数不为空
      return new BuildableScanAllWithOngoingWhereAnd(this, orConditionSets); // 创建并返回支持继续添加AND条件的构建器
    }

    @Override
    public BuildableScanAllWithOngoingWhereOr whereOr(Set<AndConditionSet> andConditionSets) { // 批量添加where条件（多个AND条件集合的OR），返回支持继续添加OR条件的构建器
      checkNotNull(andConditionSets); // 检查AND条件集合集合参数不为空
      return new BuildableScanAllWithOngoingWhereOr(this, andConditionSets); // 创建并返回支持继续添加OR条件的构建器
    }

    public Scan build() { // 构建ScanAll对象，使用空的where条件集合
      return build(ImmutableSet.of()); // 调用内部build方法，传入空的合取条件集合
    }

    private Scan build(ImmutableSet<Conjunction> conjunctions) { // 内部构建ScanAll对象的私有方法，接收合取条件集合
      return new ScanAll( // 创建并返回ScanAll实例
          namespaceName, // 命名空间名称
          tableName, // 表名
          consistency, // 一致性级别
          ImmutableMap.copyOf(attributes), // 不可变属性映射副本
          projections, // 投影列列表
          conjunctions, // 合取条件集合
          orderings, // 排序规则列表
          limit); // 结果数量限制
    }
  }

  public static class BuildableScanAllWithOngoingWhere extends BuildableScanAllWithWhere // 支持继续添加AND/OR条件的全表扫描构建器类
      implements And<BuildableScanAllWithOngoingWhereAnd>, Or<BuildableScanAllWithOngoingWhereOr> { // 实现AND和OR接口，支持继续添加条件

    private BuildableScanAllWithOngoingWhere( // 私有构造函数，接收基础构建器和初始条件
        BuildableScanAll buildable, ConditionalExpression condition) { // 接收BuildableScanAll和条件表达式
      super(buildable, condition); // 调用父类BuildableScanAllWithWhere构造函数
    }

    @Override
    public BuildableScanAllWithOngoingWhereAnd and(ConditionalExpression condition) { // 添加AND条件，返回支持继续添加AND条件的构建器
      checkNotNull(condition); // 检查条件表达式参数不为空
      where.and(condition); // 将条件添加到where对象的AND条件集合
      return new BuildableScanAllWithOngoingWhereAnd(this); // 创建并返回支持继续添加AND条件的构建器
    }

    @Override
    public BuildableScanAllWithOngoingWhereAnd and(OrConditionSet orConditionSet) { // 添加AND条件（OR条件集合），返回支持继续添加AND条件的构建器
      checkNotNull(orConditionSet); // 检查OR条件集合参数不为空
      where.and(orConditionSet); // 将OR条件集合添加到where对象的AND条件集合
      return new BuildableScanAllWithOngoingWhereAnd(this); // 创建并返回支持继续添加AND条件的构建器
    }

    @Override
    public BuildableScanAllWithOngoingWhereOr or(ConditionalExpression condition) { // 添加OR条件，返回支持继续添加OR条件的构建器
      checkNotNull(condition); // 检查条件表达式参数不为空
      where.or(condition); // 将条件添加到where对象的OR条件集合
      return new BuildableScanAllWithOngoingWhereOr(this); // 创建并返回支持继续添加OR条件的构建器
    }

    @Override
    public BuildableScanAllWithOngoingWhereOr or(AndConditionSet andConditionSet) { // 添加OR条件（AND条件集合），返回支持继续添加OR条件的构建器
      checkNotNull(andConditionSet); // 检查AND条件集合参数不为空
      where.or(andConditionSet); // 将AND条件集合添加到where对象的OR条件集合
      return new BuildableScanAllWithOngoingWhereOr(this); // 创建并返回支持继续添加OR条件的构建器
    }
  }

  public static class BuildableScanAllWithOngoingWhereAnd extends BuildableScanAllWithWhere // 仅支持继续添加AND条件的全表扫描构建器类
      implements And<BuildableScanAllWithOngoingWhereAnd> { // 实现AND接口，仅支持继续添加AND条件

    private BuildableScanAllWithOngoingWhereAnd(BuildableScanAllWithOngoingWhere buildable) { // 私有构造函数，从BuildableScanAllWithOngoingWhere转换
      super(buildable); // 调用父类构造函数，复制where对象
    }

    private BuildableScanAllWithOngoingWhereAnd( // 私有构造函数，从BuildableScanAll创建并添加OR条件集合
        BuildableScanAll buildable, OrConditionSet orConditionSet) { // 接收BuildableScanAll和OR条件集合
      super(buildable); // 调用父类构造函数
      where.and(orConditionSet); // 将OR条件集合添加到where对象的AND条件集合
    }

    private BuildableScanAllWithOngoingWhereAnd( // 私有构造函数，从BuildableScanAll创建并批量添加OR条件集合
        BuildableScanAll buildable, Set<OrConditionSet> orConditionSets) { // 接收BuildableScanAll和OR条件集合集合
      super(buildable); // 调用父类构造函数
      where.and(orConditionSets); // 将所有OR条件集合添加到where对象的AND条件集合
    }

    @Override
    public BuildableScanAllWithOngoingWhereAnd and(ConditionalExpression condition) { // 添加AND条件，返回当前构建器以支持链式调用
      checkNotNull(condition); // 检查条件表达式参数不为空
      where.and(condition); // 将条件添加到where对象的AND条件集合
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanAllWithOngoingWhereAnd and(OrConditionSet orConditionSet) { // 添加AND条件（OR条件集合），返回当前构建器以支持链式调用
      checkNotNull(orConditionSet); // 检查OR条件集合参数不为空
      where.and(orConditionSet); // 将OR条件集合添加到where对象的AND条件集合
      return this; // 返回当前构建器实例
    }
  }

  public static class BuildableScanAllWithOngoingWhereOr extends BuildableScanAllWithWhere // 仅支持继续添加OR条件的全表扫描构建器类
      implements Or<BuildableScanAllWithOngoingWhereOr> { // 实现OR接口，仅支持继续添加OR条件

    private BuildableScanAllWithOngoingWhereOr(BuildableScanAllWithOngoingWhere buildable) { // 私有构造函数，从BuildableScanAllWithOngoingWhere转换
      super(buildable); // 调用父类构造函数，复制where对象
    }

    private BuildableScanAllWithOngoingWhereOr( // 私有构造函数，从BuildableScanAll创建并添加AND条件集合
        BuildableScanAll buildable, AndConditionSet andConditionSet) { // 接收BuildableScanAll和AND条件集合
      super(buildable); // 调用父类构造函数
      where.or(andConditionSet); // 将AND条件集合添加到where对象的OR条件集合
    }

    private BuildableScanAllWithOngoingWhereOr( // 私有构造函数，从BuildableScanAll创建并批量添加AND条件集合
        BuildableScanAll buildable, Set<AndConditionSet> andConditionSets) { // 接收BuildableScanAll和AND条件集合集合
      super(buildable); // 调用父类构造函数
      where.or(andConditionSets); // 将所有AND条件集合添加到where对象的OR条件集合
    }

    @Override
    public BuildableScanAllWithOngoingWhereOr or(ConditionalExpression condition) { // 添加OR条件，返回当前构建器以支持链式调用
      checkNotNull(condition); // 检查条件表达式参数不为空
      where.or(condition); // 将条件添加到where对象的OR条件集合
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanAllWithOngoingWhereOr or(AndConditionSet andConditionSet) { // 添加OR条件（AND条件集合），返回当前构建器以支持链式调用
      checkNotNull(andConditionSet); // 检查AND条件集合参数不为空
      where.or(andConditionSet); // 将AND条件集合添加到where对象的OR条件集合
      return this; // 返回当前构建器实例
    }
  }

  public static class BuildableScanAllWithWhere // 带where条件的全表扫描构建器基类
      implements Consistency<BuildableScanAllWithWhere>, // 实现一致性接口，支持设置一致性级别
          Projection<BuildableScanAllWithWhere>, // 实现投影接口，支持指定返回的列
          Ordering<BuildableScanAllWithWhere>, // 实现排序接口，支持设置排序规则
          Limit<BuildableScanAllWithWhere>, // 实现限制接口，支持设置返回结果数量限制
          Attribute<BuildableScanAllWithWhere>, // 实现属性接口，支持设置操作属性
          AbacReadTagAttribute<BuildableScanAllWithWhere> { // 实现ABAC读标签属性接口，支持设置基于属性的访问控制读标签

    final BuildableScanAll buildableScanAll; // 全表扫描构建器引用，用于代理调用其方法
    final Where where; // where对象，用于管理条件表达式的AND/OR逻辑

    private BuildableScanAllWithWhere(BuildableScanAll buildable) { // 私有构造函数，从BuildableScanAll创建（无初始条件）
      this(buildable, null); // 调用主构造函数，传入null作为初始条件
    }

    private BuildableScanAllWithWhere( // 私有构造函数，从BuildableScanAll创建并设置初始条件
        BuildableScanAll buildable, @Nullable ConditionalExpression condition) { // 接收BuildableScanAll和可选的条件表达式
      this.buildableScanAll = buildable; // 设置全表扫描构建器引用
      this.where = new Where(condition); // 创建where对象，传入初始条件
    }

    private BuildableScanAllWithWhere(BuildableScanAllWithOngoingWhere buildable) { // 私有构造函数，从BuildableScanAllWithOngoingWhere转换
      this.buildableScanAll = buildable.buildableScanAll; // 引用传入构建器的buildableScanAll
      this.where = buildable.where; // 引用传入构建器的where对象
    }

    @Override
    public BuildableScanAllWithWhere projection(String projection) { // 添加单个投影列，返回当前构建器以支持链式调用
      buildableScanAll.projection(projection); // 代理调用buildableScanAll的projection方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanAllWithWhere projections(Collection<String> projections) { // 批量添加投影列，返回当前构建器以支持链式调用
      buildableScanAll.projections(projections); // 代理调用buildableScanAll的projections方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanAllWithWhere projections(String... projections) { // 使用可变参数添加投影列，返回当前构建器以支持链式调用
      return projections(Arrays.asList(projections)); // 转换为集合后调用projections方法
    }

    @Override
    public BuildableScanAllWithWhere ordering(Scan.Ordering ordering) { // 添加单个排序规则，返回当前构建器以支持链式调用
      buildableScanAll.ordering(ordering); // 代理调用buildableScanAll的ordering方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanAllWithWhere orderings(Collection<Scan.Ordering> orderings) { // 批量添加排序规则，返回当前构建器以支持链式调用
      buildableScanAll.orderings(orderings); // 代理调用buildableScanAll的orderings方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanAllWithWhere orderings(Scan.Ordering... orderings) { // 使用可变参数添加排序规则，返回当前构建器以支持链式调用
      return orderings(Arrays.asList(orderings)); // 转换为集合后调用orderings方法
    }

    @Override
    public BuildableScanAllWithWhere limit(int limit) { // 设置结果数量限制，返回当前构建器以支持链式调用
      buildableScanAll.limit(limit); // 代理调用buildableScanAll的limit方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanAllWithWhere consistency(com.scalar.db.api.Consistency consistency) { // 设置一致性级别，返回当前构建器以支持链式调用
      buildableScanAll.consistency(consistency); // 代理调用buildableScanAll的consistency方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanAllWithWhere attribute(String name, String value) { // 添加单个操作属性，返回当前构建器以支持链式调用
      buildableScanAll.attribute(name, value); // 代理调用buildableScanAll的attribute方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanAllWithWhere attributes(Map<String, String> attributes) { // 批量添加操作属性，返回当前构建器以支持链式调用
      buildableScanAll.attributes(attributes); // 代理调用buildableScanAll的attributes方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanAllWithWhere readTag(String policyName, String readTag) { // 设置ABAC读标签，返回当前构建器以支持链式调用
      buildableScanAll.readTag(policyName, readTag); // 代理调用buildableScanAll的readTag方法
      return this; // 返回当前构建器实例
    }

    public Scan build() { // 构建ScanAll对象，使用where对象中的条件
      return buildableScanAll.build(getConjunctions(where)); // 代理调用buildableScanAll的build方法，传入从where对象提取的合取条件集合
    }
  }

  public static class BuildableScanOrScanAllFromExisting extends BuildableScan // 从现有Scan对象创建的可构建扫描类，支持修改现有扫描操作
      implements OperationBuilder.Namespace<BuildableScanOrScanAllFromExisting>, // 实现命名空间接口，支持修改命名空间
          OperationBuilder.Table<BuildableScanOrScanAllFromExisting>, // 实现表接口，支持修改表名
          PartitionKey<BuildableScanOrScanAllFromExisting>, // 实现分区键接口，支持修改分区键
          IndexKey<BuildableScanOrScanAllFromExisting>, // 实现索引键接口，支持修改索引键
          OperationBuilder.Where<BuildableScanFromExistingWithOngoingWhere>, // 实现where接口，支持添加条件
          WhereAnd<BuildableScanFromExistingWithOngoingWhereAnd>, // 实现whereAnd接口，支持添加OR条件集合的AND条件
          WhereOr<BuildableScanFromExistingWithOngoingWhereOr>, // 实现whereOr接口，支持添加AND条件集合的OR条件
          ClearConditions<BuildableScanOrScanAllFromExisting>, // 实现清除条件接口，支持清除所有where条件
          ClearProjections<BuildableScanOrScanAllFromExisting>, // 实现清除投影接口，支持清除所有投影列
          ClearOrderings<BuildableScanOrScanAllFromExisting>, // 实现清除排序接口，支持清除所有排序规则
          ClearBoundaries<BuildableScanOrScanAllFromExisting>, // 实现清除边界接口，支持清除聚类键范围
          ClearNamespace<BuildableScanOrScanAllFromExisting>, // 实现清除命名空间接口，支持清除命名空间
          ClearAttribute<BuildableScanOrScanAllFromExisting>, // 实现清除属性接口，支持清除所有属性
          ClearAbacReadTagAttribute<BuildableScanOrScanAllFromExisting> { // 实现清除ABAC读标签接口，支持清除ABAC读标签

    private final boolean isScanWithIndex; // 标识是否为索引扫描
    private final boolean isScanAll; // 标识是否为全表扫描
    private Key indexKey; // 索引键，仅当isScanWithIndex为true时有值
    final Set<Set<ConditionalExpression>> conjunctions = new HashSet<>(); // 合取条件集合，存储所有where条件

    BuildableScanOrScanAllFromExisting(Scan scan) { // 私有构造函数，从现有Scan对象创建
      super(scan.forNamespace().orElse(null), scan.forTable().orElse(null), scan.getPartitionKey()); // 调用父类构造函数，从scan提取命名空间、表名和分区键
      isScanWithIndex = scan instanceof ScanWithIndex; // 检查scan是否为ScanWithIndex实例
      if (isScanWithIndex) { // 如果是索引扫描
        indexKey = scan.getPartitionKey(); // 获取索引键
      }
      isScanAll = scan instanceof ScanAll; // 检查scan是否为ScanAll实例
      scan.getStartClusteringKey() // 获取起始聚类键
          .ifPresent( // 如果存在
              key -> { // 处理起始聚类键
                startClusteringKey = key; // 设置起始聚类键
                startInclusive = scan.getStartInclusive(); // 设置起始包含标志
              });
      scan.getEndClusteringKey() // 获取结束聚类键
          .ifPresent( // 如果存在
              key -> { // 处理结束聚类键
                endClusteringKey = key; // 设置结束聚类键
                endInclusive = scan.getEndInclusive(); // 设置结束包含标志
              });
      limit = scan.getLimit(); // 复制结果数量限制
      orderings.addAll(scan.getOrderings()); // 复制排序规则列表
      projections.addAll(scan.getProjections()); // 复制投影列列表
      consistency = scan.getConsistency(); // 复制一致性级别
      attributes.putAll(scan.getAttributes()); // 复制操作属性映射
      conjunctions.addAll( // 复制合取条件集合
          scan.getConjunctions().stream() // 获取合取条件流
              .map(Conjunction::getConditions) // 将每个合取条件转换为条件集合
              .collect(Collectors.toSet())); // 收集为Set
    }

    @Override
    public BuildableScanOrScanAllFromExisting namespace(String namespaceName) { // 设置命名空间名称，返回当前构建器以支持链式调用
      checkNotNull(namespaceName); // 检查命名空间参数不为空
      this.namespaceName = namespaceName; // 设置命名空间名称
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting table(String tableName) { // 设置表名，返回当前构建器以支持链式调用
      checkNotNull(tableName); // 检查表名参数不为空
      this.tableName = tableName; // 设置表名
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting partitionKey(Key partitionKey) { // 设置分区键，返回当前构建器以支持链式调用
      checkNotScanWithIndexOrScanAll(); // 检查不是索引扫描或全表扫描
      checkNotNull(partitionKey); // 检查分区键参数不为空
      this.partitionKey = partitionKey; // 设置分区键
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting indexKey(Key indexKey) { // 设置索引键，返回当前构建器以支持链式调用
      checkScanWithIndex(); // 检查是索引扫描
      checkNotNull(indexKey); // 检查索引键参数不为空
      this.indexKey = indexKey; // 设置索引键
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting consistency( // 设置一致性级别，返回当前构建器以支持链式调用
        com.scalar.db.api.Consistency consistency) { // 接收一致性级别参数
      super.consistency(consistency); // 调用父类consistency方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting attribute(String name, String value) { // 添加单个操作属性，返回当前构建器以支持链式调用
      super.attribute(name, value); // 调用父类attribute方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting attributes(Map<String, String> attributes) { // 批量添加操作属性，返回当前构建器以支持链式调用
      super.attributes(attributes); // 调用父类attributes方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScan readTag(String policyName, String readTag) { // 设置ABAC读标签，返回当前构建器以支持链式调用
      super.readTag(policyName, readTag); // 调用父类readTag方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting projection(String projection) { // 添加单个投影列，返回当前构建器以支持链式调用
      super.projection(projection); // 调用父类projection方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting projections(Collection<String> projections) { // 批量添加投影列，返回当前构建器以支持链式调用
      super.projections(projections); // 调用父类projections方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting projections(String... projections) { // 使用可变参数添加投影列，返回当前构建器以支持链式调用
      super.projections(projections); // 调用父类projections方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting clearProjections() { // 清除所有投影列，返回当前构建器以支持链式调用
      this.projections.clear(); // 清空投影列列表
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting limit(int limit) { // 设置结果数量限制，返回当前构建器以支持链式调用
      super.limit(limit); // 调用父类limit方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting ordering(Scan.Ordering ordering) { // 添加单个排序规则，返回当前构建器以支持链式调用
      checkNotScanWithIndex(); // 检查不是索引扫描
      super.ordering(ordering); // 调用父类ordering方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting orderings(Collection<Scan.Ordering> orderings) { // 批量添加排序规则，返回当前构建器以支持链式调用
      checkNotScanWithIndex(); // 检查不是索引扫描
      super.orderings(orderings); // 调用父类orderings方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting orderings(Scan.Ordering... orderings) { // 使用可变参数添加排序规则，返回当前构建器以支持链式调用
      checkNotScanWithIndex(); // 检查不是索引扫描
      super.orderings(orderings); // 调用父类orderings方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting start(Key clusteringKey, boolean inclusive) { // 设置聚类键扫描起始点，返回当前构建器以支持链式调用
      checkNotScanWithIndexOrScanAll(); // 检查不是索引扫描或全表扫描
      super.start(clusteringKey, inclusive); // 调用父类start方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting end(Key clusteringKey, boolean inclusive) { // 设置聚类键扫描结束点，返回当前构建器以支持链式调用
      checkNotScanWithIndexOrScanAll(); // 检查不是索引扫描或全表扫描
      super.end(clusteringKey, inclusive); // 调用父类end方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting start(Key clusteringKey) { // 设置聚类键扫描起始点（默认包含），返回当前构建器以支持链式调用
      checkNotScanWithIndexOrScanAll(); // 检查不是索引扫描或全表扫描
      super.start(clusteringKey); // 调用父类start方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting end(Key clusteringKey) { // 设置聚类键扫描结束点（默认包含），返回当前构建器以支持链式调用
      checkNotScanWithIndexOrScanAll(); // 检查不是索引扫描或全表扫描
      super.end(clusteringKey); // 调用父类end方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithOngoingWhere where(ConditionalExpression condition) { // 添加where条件，返回支持继续添加AND/OR条件的构建器
      checkConditionsEmpty(); // 检查条件集合为空
      checkNotNull(condition); // 检查条件表达式参数不为空
      return new BuildableScanFromExistingWithOngoingWhere(this, condition); // 创建并返回支持继续添加条件的构建器
    }

    @Override
    public BuildableScanFromExistingWithOngoingWhereAnd where(OrConditionSet orConditionSet) { // 添加where条件（OR条件集合），返回支持继续添加AND条件的构建器
      checkConditionsEmpty(); // 检查条件集合为空
      checkNotNull(orConditionSet); // 检查OR条件集合参数不为空
      return new BuildableScanFromExistingWithOngoingWhereAnd(this, orConditionSet); // 创建并返回支持继续添加AND条件的构建器
    }

    @Override
    public BuildableScanFromExistingWithOngoingWhereOr where(AndConditionSet andConditionSet) { // 添加where条件（AND条件集合），返回支持继续添加OR条件的构建器
      checkConditionsEmpty(); // 检查条件集合为空
      checkNotNull(andConditionSet); // 检查AND条件集合参数不为空
      return new BuildableScanFromExistingWithOngoingWhereOr(this, andConditionSet); // 创建并返回支持继续添加OR条件的构建器
    }

    @Override
    public BuildableScanFromExistingWithOngoingWhereAnd whereAnd( // 批量添加where条件（多个OR条件集合的AND），返回支持继续添加AND条件的构建器
        Set<OrConditionSet> orConditionSets) { // 接收OR条件集合集合
      checkConditionsEmpty(); // 检查条件集合为空
      checkNotNull(orConditionSets); // 检查OR条件集合集合参数不为空
      return new BuildableScanFromExistingWithOngoingWhereAnd(this, orConditionSets); // 创建并返回支持继续添加AND条件的构建器
    }

    @Override
    public BuildableScanFromExistingWithOngoingWhereOr whereOr( // 批量添加where条件（多个AND条件集合的OR），返回支持继续添加OR条件的构建器
        Set<AndConditionSet> andConditionSets) { // 接收AND条件集合集合
      checkConditionsEmpty(); // 检查条件集合为空
      checkNotNull(andConditionSets); // 检查AND条件集合集合参数不为空
      return new BuildableScanFromExistingWithOngoingWhereOr(this, andConditionSets); // 创建并返回支持继续添加OR条件的构建器
    }

    @Override
    public BuildableScanOrScanAllFromExisting clearStart() { // 清除起始聚类键，返回当前构建器以支持链式调用
      checkNotScanWithIndexOrScanAll(); // 检查不是索引扫描或全表扫描
      this.startClusteringKey = null; // 清除起始聚类键
      this.startInclusive = false; // 重置起始包含标志
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting clearEnd() { // 清除结束聚类键，返回当前构建器以支持链式调用
      checkNotScanWithIndexOrScanAll(); // 检查不是索引扫描或全表扫描
      this.endClusteringKey = null; // 清除结束聚类键
      this.endInclusive = false; // 重置结束包含标志
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting clearOrderings() { // 清除所有排序规则，返回当前构建器以支持链式调用
      checkNotScanWithIndex(); // 检查不是索引扫描
      this.orderings.clear(); // 清空排序规则列表
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting clearConditions() { // 清除所有where条件，返回当前构建器以支持链式调用
      this.conjunctions.clear(); // 清空合取条件集合
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting clearNamespace() { // 清除命名空间，返回当前构建器以支持链式调用
      this.namespaceName = null; // 清除命名空间名称
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting clearAttributes() { // 清除所有操作属性，返回当前构建器以支持链式调用
      this.attributes.clear(); // 清空属性映射
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting clearAttribute(String name) { // 清除指定名称的操作属性，返回当前构建器以支持链式调用
      checkNotNull(name); // 检查属性名参数不为空
      attributes.remove(name); // 从属性映射中移除指定属性
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting clearReadTag(String policyName) { // 清除指定策略的ABAC读标签，返回当前构建器以支持链式调用
      AbacOperationAttributes.clearReadTag(attributes, policyName); // 通过AbacOperationAttributes工具类清除读标签
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanOrScanAllFromExisting clearReadTags() { // 清除所有ABAC读标签，返回当前构建器以支持链式调用
      AbacOperationAttributes.clearReadTags(attributes); // 通过AbacOperationAttributes工具类清除所有读标签
      return this; // 返回当前构建器实例
    }

    private void checkNotScanWithIndexOrScanAll() { // 私有方法，检查不是索引扫描或全表扫描
      if (isScanWithIndex || isScanAll) { // 如果是索引扫描或全表扫描
        throw new UnsupportedOperationException( // 抛出不支持操作异常
            CoreError
                .SCAN_BUILD_ERROR_OPERATION_NOT_SUPPORTED_WHEN_SCANNING_ALL_RECORDS_OF_DATABASE_OR_SCANNING_RECORDS_OF_DATABASE_USING_INDEX
                .buildMessage()); // 构建错误消息
      }
    }

    private void checkScanWithIndex() { // 私有方法，检查是索引扫描
      if (!isScanWithIndex) { // 如果不是索引扫描
        throw new UnsupportedOperationException( // 抛出不支持操作异常
            CoreError
                .SCAN_BUILD_ERROR_OPERATION_SUPPORTED_ONLY_WHEN_SCANNING_RECORDS_OF_DATABASE_USING_INDEX
                .buildMessage()); // 构建错误消息
      }
    }

    private void checkNotScanWithIndex() { // 私有方法，检查不是索引扫描
      if (isScanWithIndex) { // 如果是索引扫描
        throw new UnsupportedOperationException( // 抛出不支持操作异常
            CoreError
                .SCAN_BUILD_ERROR_OPERATION_NOT_SUPPORTED_WHEN_SCANNING_RECORDS_OF_DATABASE_USING_INDEX
                .buildMessage()); // 构建错误消息
      }
    }

    private void checkConditionsEmpty() { // 私有方法，检查条件集合为空
      if (!conjunctions.isEmpty()) { // 如果条件集合不为空
        throw new IllegalStateException( // 抛出非法状态异常
            CoreError.SCAN_BUILD_ERROR_OPERATION_SUPPORTED_ONLY_WHEN_NO_CONDITIONS_ARE_SPECIFIED
                .buildMessage()); // 构建错误消息
      }
    }

    @Override
    public Scan build() { // 构建Scan对象，使用合取条件集合
      return build(
          conjunctions.stream().map(Conjunction::of).collect(ImmutableSet.toImmutableSet())); // 将条件集合转换为合取条件集合后调用内部build方法
    }

    private Scan build(ImmutableSet<Conjunction> conjunctions) { // 内部构建Scan对象的私有方法，接收合取条件集合
      if (isScanWithIndex) { // 如果是索引扫描
        return new ScanWithIndex( // 创建并返回ScanWithIndex实例
            namespaceName, // 命名空间名称
            tableName, // 表名
            indexKey, // 索引键
            consistency, // 一致性级别
            ImmutableMap.copyOf(attributes), // 不可变属性映射副本
            projections, // 投影列列表
            conjunctions, // 合取条件集合
            limit); // 结果数量限制
      } else if (isScanAll) { // 如果是全表扫描
        return new ScanAll( // 创建并返回ScanAll实例
            namespaceName, // 命名空间名称
            tableName, // 表名
            consistency, // 一致性级别
            ImmutableMap.copyOf(attributes), // 不可变属性映射副本
            projections, // 投影列列表
            conjunctions, // 合取条件集合
            orderings, // 排序规则列表
            limit); // 结果数量限制
      } else { // 否则是普通扫描
        return new Scan( // 创建并返回Scan实例
            namespaceName, // 命名空间名称
            tableName, // 表名
            partitionKey, // 分区键
            consistency, // 一致性级别
            ImmutableMap.copyOf(attributes), // 不可变属性映射副本
            projections, // 投影列列表
            conjunctions, // 合取条件集合
            startClusteringKey, // 起始聚类键
            startInclusive, // 起始包含标志
            endClusteringKey, // 结束聚类键
            endInclusive, // 结束包含标志
            orderings, // 排序规则列表
            limit); // 结果数量限制
      }
    }
  }

  public static class BuildableScanFromExistingWithWhere // 从现有Scan对象创建的带where条件的可构建扫描类
      implements OperationBuilder.Namespace<BuildableScanFromExistingWithWhere>, // 实现命名空间接口，支持修改命名空间
          OperationBuilder.Table<BuildableScanFromExistingWithWhere>, // 实现表接口，支持修改表名
          PartitionKey<BuildableScanFromExistingWithWhere>, // 实现分区键接口，支持修改分区键
          ClusteringKeyFiltering<BuildableScanFromExistingWithWhere>, // 实现聚类键过滤接口，支持设置聚类键范围
          IndexKey<BuildableScanFromExistingWithWhere>, // 实现索引键接口，支持修改索引键
          Consistency<BuildableScanFromExistingWithWhere>, // 实现一致性接口，支持设置一致性级别
          Projection<BuildableScanFromExistingWithWhere>, // 实现投影接口，支持指定返回的列
          Ordering<BuildableScanFromExistingWithWhere>, // 实现排序接口，支持设置排序规则
          Limit<BuildableScanFromExistingWithWhere>, // 实现限制接口，支持设置返回结果数量限制
          Attribute<BuildableScanFromExistingWithWhere>, // 实现属性接口，支持设置操作属性
          AbacReadTagAttribute<BuildableScanFromExistingWithWhere>, // 实现ABAC读标签属性接口，支持设置基于属性的访问控制读标签
          ClearProjections<BuildableScanFromExistingWithWhere>, // 实现清除投影接口，支持清除所有投影列
          ClearOrderings<BuildableScanFromExistingWithWhere>, // 实现清除排序接口，支持清除所有排序规则
          ClearNamespace<BuildableScanFromExistingWithWhere>, // 实现清除命名空间接口，支持清除命名空间
          ClearAttribute<BuildableScanFromExistingWithWhere>, // 实现清除属性接口，支持清除所有属性
          ClearAbacReadTagAttribute<BuildableScanFromExistingWithWhere> { // 实现清除ABAC读标签接口，支持清除ABAC读标签

    private final BuildableScanOrScanAllFromExisting buildableScanFromExisting; // 基础构建器引用，用于代理调用其方法
    final Where where; // where对象，用于管理条件表达式的AND/OR逻辑

    private BuildableScanFromExistingWithWhere(BuildableScanFromExistingWithWhere buildable) { // 私有构造函数，从BuildableScanFromExistingWithWhere转换
      this.buildableScanFromExisting = buildable.buildableScanFromExisting; // 引用传入构建器的buildableScanFromExisting
      this.where = buildable.where; // 引用传入构建器的where对象
    }

    private BuildableScanFromExistingWithWhere( // 私有构造函数，从BuildableScanOrScanAllFromExisting创建并设置初始条件
        BuildableScanOrScanAllFromExisting buildable, @Nullable ConditionalExpression condition) { // 接收BuildableScanOrScanAllFromExisting和可选的条件表达式
      this.buildableScanFromExisting = buildable; // 设置基础构建器引用
      this.where = new Where(condition); // 创建where对象，传入初始条件
    }

    private BuildableScanFromExistingWithWhere(BuildableScanOrScanAllFromExisting buildable) { // 私有构造函数，从BuildableScanOrScanAllFromExisting创建（无初始条件）
      this(buildable, null); // 调用主构造函数，传入null作为初始条件
    }

    @Override
    public BuildableScanFromExistingWithWhere namespace(String namespaceName) { // 设置命名空间名称，返回当前构建器以支持链式调用
      buildableScanFromExisting.namespace(namespaceName); // 代理调用buildableScanFromExisting的namespace方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere table(String tableName) { // 设置表名，返回当前构建器以支持链式调用
      buildableScanFromExisting.table(tableName); // 代理调用buildableScanFromExisting的table方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere partitionKey(Key partitionKey) { // 设置分区键，返回当前构建器以支持链式调用
      buildableScanFromExisting.partitionKey(partitionKey); // 代理调用buildableScanFromExisting的partitionKey方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere start(Key clusteringKey, boolean inclusive) { // 设置聚类键扫描起始点，返回当前构建器以支持链式调用
      buildableScanFromExisting.start(clusteringKey, inclusive); // 代理调用buildableScanFromExisting的start方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere end(Key clusteringKey, boolean inclusive) { // 设置聚类键扫描结束点，返回当前构建器以支持链式调用
      buildableScanFromExisting.end(clusteringKey, inclusive); // 代理调用buildableScanFromExisting的end方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere indexKey(Key indexKey) { // 设置索引键，返回当前构建器以支持链式调用
      buildableScanFromExisting.indexKey(indexKey); // 代理调用buildableScanFromExisting的indexKey方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere projection(String projection) { // 添加单个投影列，返回当前构建器以支持链式调用
      buildableScanFromExisting.projections(projection); // 代理调用buildableScanFromExisting的projections方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere projections(Collection<String> projections) { // 批量添加投影列，返回当前构建器以支持链式调用
      buildableScanFromExisting.projections(projections); // 代理调用buildableScanFromExisting的projections方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere projections(String... projections) { // 使用可变参数添加投影列，返回当前构建器以支持链式调用
      return projections(Arrays.asList(projections)); // 转换为集合后调用projections方法
    }

    @Override
    public BuildableScanFromExistingWithWhere ordering(Scan.Ordering ordering) { // 添加单个排序规则，返回当前构建器以支持链式调用
      buildableScanFromExisting.ordering(ordering); // 代理调用buildableScanFromExisting的ordering方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere orderings(Collection<Scan.Ordering> orderings) { // 批量添加排序规则，返回当前构建器以支持链式调用
      buildableScanFromExisting.orderings(orderings); // 代理调用buildableScanFromExisting的orderings方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere orderings(Scan.Ordering... orderings) { // 使用可变参数添加排序规则，返回当前构建器以支持链式调用
      return orderings(Arrays.asList(orderings)); // 转换为集合后调用orderings方法
    }

    @Override
    public BuildableScanFromExistingWithWhere limit(int limit) { // 设置结果数量限制，返回当前构建器以支持链式调用
      buildableScanFromExisting.limit(limit); // 代理调用buildableScanFromExisting的limit方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere consistency( // 设置一致性级别，返回当前构建器以支持链式调用
        com.scalar.db.api.Consistency consistency) { // 接收一致性级别参数
      buildableScanFromExisting.consistency(consistency); // 代理调用buildableScanFromExisting的consistency方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere attribute(String name, String value) { // 添加单个操作属性，返回当前构建器以支持链式调用
      buildableScanFromExisting.attribute(name, value); // 代理调用buildableScanFromExisting的attribute方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere attributes(Map<String, String> attributes) { // 批量添加操作属性，返回当前构建器以支持链式调用
      buildableScanFromExisting.attributes(attributes); // 代理调用buildableScanFromExisting的attributes方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere readTag(String policyName, String readTag) { // 设置ABAC读标签，返回当前构建器以支持链式调用
      buildableScanFromExisting.readTag(policyName, readTag); // 代理调用buildableScanFromExisting的readTag方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere clearProjections() { // 清除所有投影列，返回当前构建器以支持链式调用
      buildableScanFromExisting.clearProjections(); // 代理调用buildableScanFromExisting的clearProjections方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere clearOrderings() { // 清除所有排序规则，返回当前构建器以支持链式调用
      buildableScanFromExisting.clearOrderings(); // 代理调用buildableScanFromExisting的clearOrderings方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere clearNamespace() { // 清除命名空间，返回当前构建器以支持链式调用
      buildableScanFromExisting.clearNamespace(); // 代理调用buildableScanFromExisting的clearNamespace方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere clearAttributes() { // 清除所有操作属性，返回当前构建器以支持链式调用
      buildableScanFromExisting.clearAttributes(); // 代理调用buildableScanFromExisting的clearAttributes方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere clearAttribute(String name) { // 清除指定名称的操作属性，返回当前构建器以支持链式调用
      buildableScanFromExisting.clearAttribute(name); // 代理调用buildableScanFromExisting的clearAttribute方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere clearReadTag(String policyName) { // 清除指定策略的ABAC读标签，返回当前构建器以支持链式调用
      buildableScanFromExisting.clearReadTag(policyName); // 代理调用buildableScanFromExisting的clearReadTag方法
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithWhere clearReadTags() { // 清除所有ABAC读标签，返回当前构建器以支持链式调用
      buildableScanFromExisting.clearReadTags(); // 代理调用buildableScanFromExisting的clearReadTags方法
      return this; // 返回当前构建器实例
    }

    public Scan build() { // 构建Scan对象，使用where对象中的条件
      return buildableScanFromExisting.build(getConjunctions(where)); // 代理调用buildableScanFromExisting的build方法，传入从where对象提取的合取条件集合
    }
  }

  public static class BuildableScanFromExistingWithOngoingWhere // 支持继续添加AND/OR条件的从现有Scan创建的构建器类
      extends BuildableScanFromExistingWithWhere // 继承BuildableScanFromExistingWithWhere
      implements And<BuildableScanFromExistingWithOngoingWhereAnd>, // 实现AND接口，支持继续添加AND条件
          Or<BuildableScanFromExistingWithOngoingWhereOr> { // 实现OR接口，支持继续添加OR条件

    private BuildableScanFromExistingWithOngoingWhere( // 私有构造函数，接收基础构建器和初始条件
        BuildableScanOrScanAllFromExisting buildable, ConditionalExpression condition) { // 接收BuildableScanOrScanAllFromExisting和条件表达式
      super(buildable, condition); // 调用父类BuildableScanFromExistingWithWhere构造函数
    }

    @Override
    public BuildableScanFromExistingWithOngoingWhereAnd and(ConditionalExpression condition) { // 添加AND条件，返回支持继续添加AND条件的构建器
      checkNotNull(condition); // 检查条件表达式参数不为空
      where.and(condition); // 将条件添加到where对象的AND条件集合
      return new BuildableScanFromExistingWithOngoingWhereAnd(this); // 创建并返回支持继续添加AND条件的构建器
    }

    @Override
    public BuildableScanFromExistingWithOngoingWhereAnd and(OrConditionSet orConditionSet) { // 添加AND条件（OR条件集合），返回支持继续添加AND条件的构建器
      checkNotNull(orConditionSet); // 检查OR条件集合参数不为空
      where.and(orConditionSet); // 将OR条件集合添加到where对象的AND条件集合
      return new BuildableScanFromExistingWithOngoingWhereAnd(this); // 创建并返回支持继续添加AND条件的构建器
    }

    @Override
    public BuildableScanFromExistingWithOngoingWhereOr or(ConditionalExpression condition) { // 添加OR条件，返回支持继续添加OR条件的构建器
      checkNotNull(condition); // 检查条件表达式参数不为空
      where.or(condition); // 将条件添加到where对象的OR条件集合
      return new BuildableScanFromExistingWithOngoingWhereOr(this); // 创建并返回支持继续添加OR条件的构建器
    }

    @Override
    public BuildableScanFromExistingWithOngoingWhereOr or(AndConditionSet andConditionSet) { // 添加OR条件（AND条件集合），返回支持继续添加OR条件的构建器
      checkNotNull(andConditionSet); // 检查AND条件集合参数不为空
      where.or(andConditionSet); // 将AND条件集合添加到where对象的OR条件集合
      return new BuildableScanFromExistingWithOngoingWhereOr(this); // 创建并返回支持继续添加OR条件的构建器
    }
  }

  public static class BuildableScanFromExistingWithOngoingWhereOr // 仅支持继续添加OR条件的从现有Scan创建的构建器类
      extends BuildableScanFromExistingWithWhere // 继承BuildableScanFromExistingWithWhere
      implements Or<BuildableScanFromExistingWithOngoingWhereOr> { // 实现OR接口，仅支持继续添加OR条件

    private BuildableScanFromExistingWithOngoingWhereOr( // 私有构造函数，从BuildableScanFromExistingWithOngoingWhere转换
        BuildableScanFromExistingWithOngoingWhere buildable) { // 接收BuildableScanFromExistingWithOngoingWhere
      super(buildable); // 调用父类构造函数，复制where对象
    }

    private BuildableScanFromExistingWithOngoingWhereOr( // 私有构造函数，从BuildableScanOrScanAllFromExisting创建并添加AND条件集合
        BuildableScanOrScanAllFromExisting buildable, AndConditionSet andConditionSet) { // 接收BuildableScanOrScanAllFromExisting和AND条件集合
      super(buildable); // 调用父类构造函数
      where.or(andConditionSet); // 将AND条件集合添加到where对象的OR条件集合
    }

    private BuildableScanFromExistingWithOngoingWhereOr( // 私有构造函数，从BuildableScanOrScanAllFromExisting创建并批量添加AND条件集合
        BuildableScanOrScanAllFromExisting buildable, Set<AndConditionSet> andConditionSets) { // 接收BuildableScanOrScanAllFromExisting和AND条件集合集合
      super(buildable); // 调用父类构造函数
      where.or(andConditionSets); // 将所有AND条件集合添加到where对象的OR条件集合
    }

    @Override
    public BuildableScanFromExistingWithOngoingWhereOr or(ConditionalExpression condition) { // 添加OR条件，返回当前构建器以支持链式调用
      checkNotNull(condition); // 检查条件表达式参数不为空
      where.or(condition); // 将条件添加到where对象的OR条件集合
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithOngoingWhereOr or(AndConditionSet andConditionSet) { // 添加OR条件（AND条件集合），返回当前构建器以支持链式调用
      checkNotNull(andConditionSet); // 检查AND条件集合参数不为空
      where.or(andConditionSet); // 将AND条件集合添加到where对象的OR条件集合
      return this; // 返回当前构建器实例
    }
  }

  public static class BuildableScanFromExistingWithOngoingWhereAnd // 仅支持继续添加AND条件的从现有Scan创建的构建器类
      extends BuildableScanFromExistingWithWhere // 继承BuildableScanFromExistingWithWhere
      implements And<BuildableScanFromExistingWithOngoingWhereAnd> { // 实现AND接口，仅支持继续添加AND条件

    private BuildableScanFromExistingWithOngoingWhereAnd( // 私有构造函数，从BuildableScanFromExistingWithOngoingWhere转换
        BuildableScanFromExistingWithOngoingWhere buildable) { // 接收BuildableScanFromExistingWithOngoingWhere
      super(buildable); // 调用父类构造函数，复制where对象
    }

    private BuildableScanFromExistingWithOngoingWhereAnd( // 私有构造函数，从BuildableScanOrScanAllFromExisting创建并添加OR条件集合
        BuildableScanOrScanAllFromExisting buildable, OrConditionSet orConditionSet) { // 接收BuildableScanOrScanAllFromExisting和OR条件集合
      super(buildable); // 调用父类构造函数
      where.and(orConditionSet); // 将OR条件集合添加到where对象的AND条件集合
    }

    private BuildableScanFromExistingWithOngoingWhereAnd( // 私有构造函数，从BuildableScanOrScanAllFromExisting创建并批量添加OR条件集合
        BuildableScanOrScanAllFromExisting buildable, Set<OrConditionSet> orConditionSets) { // 接收BuildableScanOrScanAllFromExisting和OR条件集合集合
      super(buildable); // 调用父类构造函数
      where.and(orConditionSets); // 将所有OR条件集合添加到where对象的AND条件集合
    }

    @Override
    public BuildableScanFromExistingWithOngoingWhereAnd and(ConditionalExpression condition) { // 添加AND条件，返回当前构建器以支持链式调用
      checkNotNull(condition); // 检查条件表达式参数不为空
      where.and(condition); // 将条件添加到where对象的AND条件集合
      return this; // 返回当前构建器实例
    }

    @Override
    public BuildableScanFromExistingWithOngoingWhereAnd and(OrConditionSet orConditionSet) { // 添加AND条件（OR条件集合），返回当前构建器以支持链式调用
      checkNotNull(orConditionSet); // 检查OR条件集合参数不为空
      where.and(orConditionSet); // 将OR条件集合添加到where对象的AND条件集合
      return this; // 返回当前构建器实例
    }
  }
}