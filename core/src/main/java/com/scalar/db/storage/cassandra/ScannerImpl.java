package com.scalar.db.storage.cassandra;

import static com.google.common.base.Preconditions.checkNotNull;

import com.datastax.driver.core.ResultSet;
import com.datastax.driver.core.Row;
import com.scalar.db.api.Result;
import com.scalar.db.common.AbstractScanner;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.NotThreadSafe;

@NotThreadSafe
public final class ScannerImpl extends AbstractScanner { // Cassandra存储实现的Scanner类，用于遍历Cassandra查询结果集，继承自AbstractScanner抽象类，标记为非线程安全
  private final ResultSet resultSet; // Cassandra驱动返回的ResultSet对象，包含查询结果的所有行，通过迭代方式逐行获取
  private final ResultInterpreter resultInterpreter; // 结果解释器，负责将Cassandra的Row对象转换为ScalarDB的Result对象，封装了列值映射和类型转换逻辑

  public ScannerImpl(ResultSet resultSet, ResultInterpreter resultInterpreter) { // 构造函数，初始化Scanner实例，接收Cassandra的ResultSet和结果解释器
    this.resultSet = checkNotNull(resultSet); // 校验ResultSet不为null，否则抛出NullPointerException，确保查询结果集有效
    this.resultInterpreter = checkNotNull(resultInterpreter); // 校验ResultInterpreter不为null，否则抛出NullPointerException，确保结果解释器可用
  }

  @Override
  @Nonnull
  public Optional<Result> one() { // 获取查询结果集中的下一行数据，返回Optional包装的Result对象，标记为非空返回值
    Row row = resultSet.one(); // 从ResultSet中获取下一行数据，如果没有更多行则返回null
    if (row == null) { // 判断是否已遍历完所有结果行
      return Optional.empty(); // 返回空的Optional对象，表示没有更多数据
    }
    return Optional.of(resultInterpreter.interpret(row)); // 使用结果解释器将Cassandra的Row对象转换为ScalarDB的Result对象，并包装为Optional返回
  }

  @Override
  @Nonnull
  public List<Result> all() { // 获取查询结果集中的所有剩余行数据，返回Result列表，标记为非空返回值
    List<Result> results = new ArrayList<>(); // 创建ArrayList用于存储所有转换后的Result对象
    resultSet.forEach(r -> results.add(resultInterpreter.interpret(r))); // 遍历ResultSet中的每一行，使用结果解释器转换为Result对象并添加到列表中
    return results; // 返回包含所有Result对象的列表
  }

  @Override
  public void close() {} // 关闭Scanner资源，Cassandra的ResultSet不需要显式关闭，因此实现为空方法
}
