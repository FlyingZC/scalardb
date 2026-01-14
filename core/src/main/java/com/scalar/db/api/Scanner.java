package com.scalar.db.api;

import com.scalar.db.exception.storage.ExecutionException;
import java.io.Closeable;
import java.util.List;
import java.util.Optional;

/**
 * A scanner abstraction for iterating results.
 *
 * @author Hiroyuki Yamada
 */
public interface Scanner extends Closeable, Iterable<Result> { // Scanner接口：用于迭代查询结果的扫描器抽象，继承Closeable和Iterable接口，支持关闭和迭代操作

  /**
   * Returns the next result.
   *
   * @return an {@code Optional} containing the next result if available, or empty if no more
   *     results
   * @throws ExecutionException if the operation fails
   */
  Optional<Result> one() throws ExecutionException; // 获取下一个查询结果，返回Optional包装的Result对象，如果没有更多结果则返回空，操作失败时抛出ExecutionException异常

  /**
   * Returns all remaining results.
   *
   * @return a {@code List} containing all remaining results
   * @throws ExecutionException if the operation fails
   */
  List<Result> all() throws ExecutionException; // 获取所有剩余的查询结果，返回包含所有剩余Result对象的列表，操作失败时抛出ExecutionException异常
}
