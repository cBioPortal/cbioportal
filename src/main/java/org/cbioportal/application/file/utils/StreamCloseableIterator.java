package org.cbioportal.application.file.utils;

import java.util.Iterator;
import java.util.stream.Stream;

public final class StreamCloseableIterator<T> implements CloseableIterator<T> {

  private final Stream<T> stream;
  private final Iterator<T> iterator;

  public StreamCloseableIterator(Stream<T> stream) {
    this.stream = stream;
    this.iterator = stream.iterator();
  }

  @Override
  public boolean hasNext() {
    return iterator.hasNext();
  }

  @Override
  public T next() {
    return iterator.next();
  }

  @Override
  public void close() {
    stream.close();
  }
}
