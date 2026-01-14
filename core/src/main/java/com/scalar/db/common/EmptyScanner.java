package com.scalar.db.common; // 定义包路径，属于scalardb框架的common通用模块

import com.scalar.db.api.Result; // 导入Result接口，用于表示查询结果
import com.scalar.db.api.Scanner; // 导入Scanner接口，定义扫描器的标准行为
import java.util.Collections; // 导入集合工具类，用于创建不可变的空集合
import java.util.Iterator; // 导入迭代器接口，用于遍历结果集
import java.util.List; // 导入List接口，用于批量返回查询结果
import java.util.Optional; // 导入Optional类，用于封装可能为空的返回值
import javax.annotation.Nonnull; // 导入Nonnull注解，表示返回值不会为null
import javax.annotation.concurrent.NotThreadSafe; // 导入NotThreadSafe注解，标记类非线程安全

@NotThreadSafe // 标注该类不是线程安全的，不适合在多线程环境中并发使用
public class EmptyScanner implements Scanner { // 空扫描器实现类，实现了Scanner接口，用于表示不包含任何结果的扫描操作

  @Override // 重写Scanner接口的one方法，用于获取单个结果
  public Optional<Result> one() { // 返回一个空的Optional对象，表示没有查询结果
    return Optional.empty(); // 返回预设的空Optional实例，避免null指针异常
  }

  @Override // 重写Scanner接口的all方法，用于获取所有结果
  public List<Result> all() { // 返回一个空的不可变列表，表示没有查询结果
    return Collections.emptyList(); // 返回预设的空列表实例，节省内存且线程安全
  }

  @Override // 重写Scanner接口的close方法，用于释放资源
  public void close() {} // 空实现，因为EmptyScanner不持有任何需要释放的资源

  @Override // 重写Scanner接口的iterator方法，用于获取迭代器
  @Nonnull // 标注返回值永远不会为null
  public Iterator<Result> iterator() { // 返回一个空的迭代器，用于遍历空结果集
    return Collections.emptyIterator(); // 返回预设的空迭代器实例，符合迭代器协议
  }
}