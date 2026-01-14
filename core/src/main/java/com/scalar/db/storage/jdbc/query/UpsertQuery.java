package com.scalar.db.storage.jdbc.query; // 定义包路径，该包包含JDBC存储引擎的查询相关类

import com.scalar.db.api.TableMetadata; // 导入表元数据接口，用于获取表的结构信息
import com.scalar.db.io.Column; // 导入列类，表示数据库中的列值
import com.scalar.db.io.Key; // 导入键类，表示主键
import com.scalar.db.storage.jdbc.RdbEngineStrategy; // 导入关系型数据库引擎策略接口，用于处理不同数据库的SQL生成
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs注解，用于抑制特定的警告
import java.util.Map; // 导入Map接口，用于存储键值对
import java.util.Optional; // 导入Optional类，用于可能为空的值

public interface UpsertQuery extends Query { // 定义UpsertQuery接口，继承Query接口，用于表示Upsert（插入或更新）操作的SQL查询

  class Builder { // 定义Builder内部类，采用建造者模式用于构建UpsertQuery对象
    final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略，用于根据不同数据库类型生成相应的Upsert SQL语句
    final String schema; // 数据库模式名（schema），用于指定表所在的命名空间
    final String table; // 表名，用于指定要执行Upsert操作的表
    final TableMetadata tableMetadata; // 表元数据，包含表的列信息、主键信息等结构化数据
    Key partitionKey; // 分区键，用于标识数据分区，是主键的一部分
    Optional<Key> clusteringKey; // 聚集键（可选），用于标识分区内的数据排序，是主键的另一部分
    Map<String, Column<?>> columns; // 列映射，存储要插入或更新的列名和对应的列值

    Builder(RdbEngineStrategy rdbEngine, String schema, String table, TableMetadata tableMetadata) { // Builder构造函数，初始化UpsertQuery构建器所需的参数
      this.rdbEngine = rdbEngine; // 设置关系型数据库引擎策略
      this.schema = schema; // 设置数据库模式名
      this.table = table; // 设置表名
      this.tableMetadata = tableMetadata; // 设置表元数据
    }

    @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告，允许返回可变对象的引用
    public Builder values( // 定义values方法，用于设置Upsert操作的键值数据
        Key partitionKey, Optional<Key> clusteringKey, Map<String, Column<?>> columns) { // 方法参数：分区键、可选的聚集键、列映射
      this.partitionKey = partitionKey; // 设置分区键
      this.clusteringKey = clusteringKey; // 设置聚集键
      this.columns = columns; // 设置列映射
      return this; // 返回当前Builder对象，支持链式调用
    }

    public UpsertQuery build() { // 定义build方法，用于构建最终的UpsertQuery对象
      return rdbEngine.buildUpsertQuery(this); // 委托给关系型数据库引擎策略来构建UpsertQuery，不同数据库有不同的实现
    }
  }
}
