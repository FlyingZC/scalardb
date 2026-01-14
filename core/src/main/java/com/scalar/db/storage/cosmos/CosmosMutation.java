package com.scalar.db.storage.cosmos; // 定义包名，位于com.scalar.db.storage.cosmos包下

import static com.scalar.db.storage.cosmos.CosmosUtils.quoteKeyword; // 静态导入CosmosUtils工具类的quoteKeyword方法，用于关键字引号转义

import com.azure.cosmos.models.CosmosStoredProcedureRequestOptions; // 导入Azure Cosmos DB存储过程请求选项类
import com.scalar.db.api.Delete; // 导入ScalarDB的删除操作API
import com.scalar.db.api.DeleteIf; // 导入ScalarDB的条件删除操作API
import com.scalar.db.api.DeleteIfExists; // 导入ScalarDB的存在即删除操作API
import com.scalar.db.api.Mutation; // 导入ScalarDB的变更操作基类API
import com.scalar.db.api.MutationCondition; // 导入ScalarDB的变更条件API
import com.scalar.db.api.Put; // 导入ScalarDB的插入/更新操作API
import com.scalar.db.api.PutIf; // 导入ScalarDB的条件插入/更新操作API
import com.scalar.db.api.PutIfExists; // 导入ScalarDB的存在即插入/更新操作API
import com.scalar.db.api.PutIfNotExists; // 导入ScalarDB的不存在即插入操作API
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的表元数据API
import com.scalar.db.io.Column; // 导入ScalarDB的列定义类
import java.util.Collection; // 导入Java集合接口
import java.util.Collections; // 导入Java集合工具类
import java.util.Map; // 导入Java Map接口
import javax.annotation.Nonnull; // 导入非空注解，用于标记返回值或参数不能为null
import javax.annotation.concurrent.Immutable; // 导入不可变注解，标记类为线程安全的不可变对象
import org.jooq.Field; // 导入jOOQ的数据库字段类
import org.jooq.SQLDialect; // 导入jOOQ的SQL方言枚举
import org.jooq.SelectConditionStep; // 导入jOOQ的带条件的SELECT查询步骤类
import org.jooq.impl.DSL; // 导入jOOQ的DSL构建器类

/** A class to treating utilities for a mutation */ // 类级别的JavaDoc注释，说明这是处理变更操作的工具类
@Immutable // 使用不可变注解标记，确保该类实例创建后不可修改，保证线程安全
public class CosmosMutation extends CosmosOperation { // 定义CosmosMutation类，继承自CosmosOperation基类，封装Cosmos DB的变更操作逻辑
  CosmosMutation(Mutation mutation, TableMetadata metadata) { // 构造函数，接收变更操作对象和表元数据，初始化CosmosMutation实例
    super(mutation, metadata); // 调用父类CosmosOperation的构造函数，传递变更操作和表元数据进行初始化
  } // 构造函数结束

  @Nonnull // 使用非空注解标记，确保返回值不为null
  public MutationType getMutationType() { // 获取变更操作类型的方法，返回MutationType枚举值
    Mutation mutation = (Mutation) getOperation(); // 获取当前操作的Mutation对象，强制类型转换为Mutation类型
    if (!mutation.getCondition().isPresent()) { // 判断变更操作是否没有条件约束
      if (mutation instanceof Put) { // 如果是Put操作（插入或更新）
        return MutationType.PUT; // 返回PUT类型，表示无条件的插入/更新操作
      } else { // 如果不是Put操作
        assert mutation instanceof Delete; // 断言该操作是Delete操作，用于代码验证
        return MutationType.DELETE_IF; // 返回DELETE_IF类型，表示无条件的删除操作
      } // 条件判断结束
    } // 无条件判断结束

    MutationCondition condition = mutation.getCondition().get(); // 获取变更操作的条件对象
    if (condition instanceof PutIfNotExists) { // 判断条件是否为"不存在即插入"类型
      return MutationType.PUT_IF_NOT_EXISTS; // 返回PUT_IF_NOT_EXISTS类型，表示仅当记录不存在时才插入
    } else if (condition instanceof PutIfExists || condition instanceof PutIf) { // 判断条件是否为"存在即插入"或"条件插入"类型
      return MutationType.PUT_IF; // 返回PUT_IF类型，表示在特定条件下插入/更新记录
    } else { // 其他条件类型
      assert condition instanceof DeleteIf || condition instanceof DeleteIfExists; // 断言条件是删除相关类型
      return MutationType.DELETE_IF; // 返回DELETE_IF类型，表示在特定条件下删除记录
    } // 条件类型判断结束
  } // getMutationType方法结束

  @Nonnull // 使用非空注解标记，确保返回值不为null
  public Record makeRecord() { // 创建Record对象的方法，用于构建Cosmos DB的记录表示
    Mutation mutation = (Mutation) getOperation(); // 获取当前操作的Mutation对象，强制类型转换为Mutation类型

    if (mutation instanceof Delete) { // 判断是否为删除操作
      return new Record(); // 如果是删除操作，返回空的Record对象，因为删除不需要记录数据
    } // 判断结束
    Put put = (Put) mutation; // 将Mutation对象强制转换为Put类型

    return new Record( // 创建并返回Record对象，包含记录的所有信息
        getId(), // 设置记录的唯一标识ID
        getConcatenatedPartitionKey(), // 设置连接后的分区键
        toMap(put.getPartitionKey().getColumns()), // 将分区键列转换为Map格式
        put.getClusteringKey().map(k -> toMap(k.getColumns())).orElse(Collections.emptyMap()), // 将聚类键列转换为Map格式，如果不存在则返回空Map
        toMapForPut(put)); // 将Put操作的所有列转换为Map格式
  } // makeRecord方法结束

  @Nonnull // 使用非空注解标记，确保返回值不为null
  public String makeConditionalQuery() { // 构建条件查询SQL语句的方法，用于执行带条件的变更操作
    Mutation mutation = (Mutation) getOperation(); // 获取当前操作的Mutation对象，强制类型转换为Mutation类型

    SelectConditionStep<org.jooq.Record> select; // 声明jOOQ的条件查询步骤对象
    if (isPrimaryKeySpecified()) { // 判断是否指定了完整的主键（分区键+聚类键）
      String id = getId(); // 获取记录的唯一标识ID
      select = DSL.using(SQLDialect.DEFAULT).selectFrom("Record r").where(DSL.field("r.id").eq(id)); // 使用jOOQ构建基于ID的查询语句，从Record表中查询指定ID的记录
    } else { // 如果没有指定完整主键
      String concatenatedPartitionKey = getConcatenatedPartitionKey(); // 获取连接后的分区键
      select = // 构建基于分区键的查询语句
          DSL.using(SQLDialect.DEFAULT) // 使用默认SQL方言创建jOOQ DSL上下文
              .selectFrom("Record r") // 从Record表中选择记录，别名为r
              .where(DSL.field("r.concatenatedPartitionKey").eq(concatenatedPartitionKey)); // 添加WHERE条件，匹配连接后的分区键

      mutation // 对mutation对象进行操作
          .getClusteringKey() // 获取聚类键（如果存在）
          .ifPresent( // 如果聚类键存在，则执行以下操作
              k -> { // 使用lambda表达式处理聚类键
                ValueBinder binder = new ValueBinder(); // 创建值绑定器对象，用于将列值绑定到SQL查询中
                k.getColumns() // 获取聚类键的所有列
                    .forEach( // 遍历每一列
                        c -> { // 使用lambda表达式处理每一列
                          Field<Object> field = // 创建jOOQ字段对象
                              DSL.field("r.clusteringKey" + quoteKeyword(c.getName())); // 构建聚类键字段名，使用quoteKeyword处理关键字
                          binder.set(s -> select.and(field.equal(s))); // 设置值绑定器，将字段值添加到查询的AND条件中
                          c.accept(binder); // 让列访问值绑定器，将列值绑定到SQL参数
                        }); // forEach循环结束
              }); // ifPresent结束
    } // 主键判断结束

    ConditionalQueryBuilder builder = new ConditionalQueryBuilder(select); // 创建条件查询构建器对象，传入基础查询
    mutation.getCondition().ifPresent(c -> c.accept(builder)); // 如果变更操作有条件，则让条件访问构建器，将条件转换为SQL WHERE子句

    return builder.getQuery(); // 返回构建完成的条件查询SQL语句字符串
  } // makeConditionalQuery方法结束

  @Nonnull // 使用非空注解标记，确保返回值不为null
  public CosmosStoredProcedureRequestOptions getStoredProcedureOptions() { // 获取Cosmos DB存储过程请求选项的方法
    return new CosmosStoredProcedureRequestOptions().setPartitionKey(getCosmosPartitionKey()); // 创建存储过程请求选项对象，并设置分区键值，用于路由到正确的分区
  } // getStoredProcedureOptions方法结束

  private Map<String, Object> toMap(Collection<Column<?>> columns) { // 将列集合转换为Map的私有方法，用于将ScalarDB列转换为Cosmos DB可用的键值对格式
    MapVisitor visitor = new MapVisitor(); // 创建Map访问器对象，用于遍历列并收集键值对
    columns.forEach(c -> c.accept(visitor)); // 遍历所有列，让每列访问Map访问器，将列名和值添加到Map中
    return visitor.get(); // 返回Map访问器收集到的键值对Map
  } // toMap方法结束

  private Map<String, Object> toMapForPut(Put put) { // 将Put操作的所有列转换为Map的私有方法，用于构建Cosmos DB记录的完整数据
    MapVisitor visitor = new MapVisitor(); // 创建Map访问器对象
    put.getColumns().values().forEach(c -> c.accept(visitor)); // 遍历Put操作的所有列值，让每列访问Map访问器
    return visitor.get(); // 返回包含所有列数据的键值对Map
  } // toMapForPut方法结束

  public enum MutationType { // 定义变更操作类型的枚举，用于区分不同类型的变更操作
    PUT, // 表示无条件的插入/更新操作
    PUT_IF_NOT_EXISTS, // 表示不存在即插入操作
    PUT_IF, // 表示条件插入/更新操作
    DELETE_IF, // 表示条件删除操作
  } // MutationType枚举定义结束
} // CosmosMutation类定义结束