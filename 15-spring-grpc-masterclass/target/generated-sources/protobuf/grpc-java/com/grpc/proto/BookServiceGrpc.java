package com.grpc.proto;

import static io.grpc.MethodDescriptor.generateFullMethodName;

/**
 */
@javax.annotation.Generated(
    value = "by gRPC proto compiler (version 1.62.2)",
    comments = "Source: book.proto")
@io.grpc.stub.annotations.GrpcGenerated
public final class BookServiceGrpc {

  private BookServiceGrpc() {}

  public static final java.lang.String SERVICE_NAME = "book.BookService";

  // Static method descriptors that strictly reflect the proto.
  private static volatile io.grpc.MethodDescriptor<com.grpc.proto.GetBookRequest,
      com.grpc.proto.Book> getGetBookMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "GetBook",
      requestType = com.grpc.proto.GetBookRequest.class,
      responseType = com.grpc.proto.Book.class,
      methodType = io.grpc.MethodDescriptor.MethodType.UNARY)
  public static io.grpc.MethodDescriptor<com.grpc.proto.GetBookRequest,
      com.grpc.proto.Book> getGetBookMethod() {
    io.grpc.MethodDescriptor<com.grpc.proto.GetBookRequest, com.grpc.proto.Book> getGetBookMethod;
    if ((getGetBookMethod = BookServiceGrpc.getGetBookMethod) == null) {
      synchronized (BookServiceGrpc.class) {
        if ((getGetBookMethod = BookServiceGrpc.getGetBookMethod) == null) {
          BookServiceGrpc.getGetBookMethod = getGetBookMethod =
              io.grpc.MethodDescriptor.<com.grpc.proto.GetBookRequest, com.grpc.proto.Book>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.UNARY)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "GetBook"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.grpc.proto.GetBookRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.grpc.proto.Book.getDefaultInstance()))
              .setSchemaDescriptor(new BookServiceMethodDescriptorSupplier("GetBook"))
              .build();
        }
      }
    }
    return getGetBookMethod;
  }

  private static volatile io.grpc.MethodDescriptor<com.grpc.proto.CreateBookRequest,
      com.grpc.proto.Book> getCreateBookMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "CreateBook",
      requestType = com.grpc.proto.CreateBookRequest.class,
      responseType = com.grpc.proto.Book.class,
      methodType = io.grpc.MethodDescriptor.MethodType.UNARY)
  public static io.grpc.MethodDescriptor<com.grpc.proto.CreateBookRequest,
      com.grpc.proto.Book> getCreateBookMethod() {
    io.grpc.MethodDescriptor<com.grpc.proto.CreateBookRequest, com.grpc.proto.Book> getCreateBookMethod;
    if ((getCreateBookMethod = BookServiceGrpc.getCreateBookMethod) == null) {
      synchronized (BookServiceGrpc.class) {
        if ((getCreateBookMethod = BookServiceGrpc.getCreateBookMethod) == null) {
          BookServiceGrpc.getCreateBookMethod = getCreateBookMethod =
              io.grpc.MethodDescriptor.<com.grpc.proto.CreateBookRequest, com.grpc.proto.Book>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.UNARY)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "CreateBook"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.grpc.proto.CreateBookRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.grpc.proto.Book.getDefaultInstance()))
              .setSchemaDescriptor(new BookServiceMethodDescriptorSupplier("CreateBook"))
              .build();
        }
      }
    }
    return getCreateBookMethod;
  }

  private static volatile io.grpc.MethodDescriptor<com.grpc.proto.UpdateBookRequest,
      com.grpc.proto.Book> getUpdateBookMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "UpdateBook",
      requestType = com.grpc.proto.UpdateBookRequest.class,
      responseType = com.grpc.proto.Book.class,
      methodType = io.grpc.MethodDescriptor.MethodType.UNARY)
  public static io.grpc.MethodDescriptor<com.grpc.proto.UpdateBookRequest,
      com.grpc.proto.Book> getUpdateBookMethod() {
    io.grpc.MethodDescriptor<com.grpc.proto.UpdateBookRequest, com.grpc.proto.Book> getUpdateBookMethod;
    if ((getUpdateBookMethod = BookServiceGrpc.getUpdateBookMethod) == null) {
      synchronized (BookServiceGrpc.class) {
        if ((getUpdateBookMethod = BookServiceGrpc.getUpdateBookMethod) == null) {
          BookServiceGrpc.getUpdateBookMethod = getUpdateBookMethod =
              io.grpc.MethodDescriptor.<com.grpc.proto.UpdateBookRequest, com.grpc.proto.Book>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.UNARY)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "UpdateBook"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.grpc.proto.UpdateBookRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.grpc.proto.Book.getDefaultInstance()))
              .setSchemaDescriptor(new BookServiceMethodDescriptorSupplier("UpdateBook"))
              .build();
        }
      }
    }
    return getUpdateBookMethod;
  }

  private static volatile io.grpc.MethodDescriptor<com.grpc.proto.DeleteBookRequest,
      com.grpc.proto.DeleteBookResponse> getDeleteBookMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "DeleteBook",
      requestType = com.grpc.proto.DeleteBookRequest.class,
      responseType = com.grpc.proto.DeleteBookResponse.class,
      methodType = io.grpc.MethodDescriptor.MethodType.UNARY)
  public static io.grpc.MethodDescriptor<com.grpc.proto.DeleteBookRequest,
      com.grpc.proto.DeleteBookResponse> getDeleteBookMethod() {
    io.grpc.MethodDescriptor<com.grpc.proto.DeleteBookRequest, com.grpc.proto.DeleteBookResponse> getDeleteBookMethod;
    if ((getDeleteBookMethod = BookServiceGrpc.getDeleteBookMethod) == null) {
      synchronized (BookServiceGrpc.class) {
        if ((getDeleteBookMethod = BookServiceGrpc.getDeleteBookMethod) == null) {
          BookServiceGrpc.getDeleteBookMethod = getDeleteBookMethod =
              io.grpc.MethodDescriptor.<com.grpc.proto.DeleteBookRequest, com.grpc.proto.DeleteBookResponse>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.UNARY)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "DeleteBook"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.grpc.proto.DeleteBookRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.grpc.proto.DeleteBookResponse.getDefaultInstance()))
              .setSchemaDescriptor(new BookServiceMethodDescriptorSupplier("DeleteBook"))
              .build();
        }
      }
    }
    return getDeleteBookMethod;
  }

  private static volatile io.grpc.MethodDescriptor<com.grpc.proto.ListBooksRequest,
      com.grpc.proto.Book> getListBooksMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "ListBooks",
      requestType = com.grpc.proto.ListBooksRequest.class,
      responseType = com.grpc.proto.Book.class,
      methodType = io.grpc.MethodDescriptor.MethodType.SERVER_STREAMING)
  public static io.grpc.MethodDescriptor<com.grpc.proto.ListBooksRequest,
      com.grpc.proto.Book> getListBooksMethod() {
    io.grpc.MethodDescriptor<com.grpc.proto.ListBooksRequest, com.grpc.proto.Book> getListBooksMethod;
    if ((getListBooksMethod = BookServiceGrpc.getListBooksMethod) == null) {
      synchronized (BookServiceGrpc.class) {
        if ((getListBooksMethod = BookServiceGrpc.getListBooksMethod) == null) {
          BookServiceGrpc.getListBooksMethod = getListBooksMethod =
              io.grpc.MethodDescriptor.<com.grpc.proto.ListBooksRequest, com.grpc.proto.Book>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.SERVER_STREAMING)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "ListBooks"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.grpc.proto.ListBooksRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.grpc.proto.Book.getDefaultInstance()))
              .setSchemaDescriptor(new BookServiceMethodDescriptorSupplier("ListBooks"))
              .build();
        }
      }
    }
    return getListBooksMethod;
  }

  private static volatile io.grpc.MethodDescriptor<com.grpc.proto.CreateBookRequest,
      com.grpc.proto.CreateBooksResponse> getCreateBooksMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "CreateBooks",
      requestType = com.grpc.proto.CreateBookRequest.class,
      responseType = com.grpc.proto.CreateBooksResponse.class,
      methodType = io.grpc.MethodDescriptor.MethodType.CLIENT_STREAMING)
  public static io.grpc.MethodDescriptor<com.grpc.proto.CreateBookRequest,
      com.grpc.proto.CreateBooksResponse> getCreateBooksMethod() {
    io.grpc.MethodDescriptor<com.grpc.proto.CreateBookRequest, com.grpc.proto.CreateBooksResponse> getCreateBooksMethod;
    if ((getCreateBooksMethod = BookServiceGrpc.getCreateBooksMethod) == null) {
      synchronized (BookServiceGrpc.class) {
        if ((getCreateBooksMethod = BookServiceGrpc.getCreateBooksMethod) == null) {
          BookServiceGrpc.getCreateBooksMethod = getCreateBooksMethod =
              io.grpc.MethodDescriptor.<com.grpc.proto.CreateBookRequest, com.grpc.proto.CreateBooksResponse>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.CLIENT_STREAMING)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "CreateBooks"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.grpc.proto.CreateBookRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.grpc.proto.CreateBooksResponse.getDefaultInstance()))
              .setSchemaDescriptor(new BookServiceMethodDescriptorSupplier("CreateBooks"))
              .build();
        }
      }
    }
    return getCreateBooksMethod;
  }

  private static volatile io.grpc.MethodDescriptor<com.grpc.proto.BookChatMessage,
      com.grpc.proto.BookChatMessage> getBookChatMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "BookChat",
      requestType = com.grpc.proto.BookChatMessage.class,
      responseType = com.grpc.proto.BookChatMessage.class,
      methodType = io.grpc.MethodDescriptor.MethodType.BIDI_STREAMING)
  public static io.grpc.MethodDescriptor<com.grpc.proto.BookChatMessage,
      com.grpc.proto.BookChatMessage> getBookChatMethod() {
    io.grpc.MethodDescriptor<com.grpc.proto.BookChatMessage, com.grpc.proto.BookChatMessage> getBookChatMethod;
    if ((getBookChatMethod = BookServiceGrpc.getBookChatMethod) == null) {
      synchronized (BookServiceGrpc.class) {
        if ((getBookChatMethod = BookServiceGrpc.getBookChatMethod) == null) {
          BookServiceGrpc.getBookChatMethod = getBookChatMethod =
              io.grpc.MethodDescriptor.<com.grpc.proto.BookChatMessage, com.grpc.proto.BookChatMessage>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.BIDI_STREAMING)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "BookChat"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.grpc.proto.BookChatMessage.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.grpc.proto.BookChatMessage.getDefaultInstance()))
              .setSchemaDescriptor(new BookServiceMethodDescriptorSupplier("BookChat"))
              .build();
        }
      }
    }
    return getBookChatMethod;
  }

  /**
   * Creates a new async stub that supports all call types for the service
   */
  public static BookServiceStub newStub(io.grpc.Channel channel) {
    io.grpc.stub.AbstractStub.StubFactory<BookServiceStub> factory =
      new io.grpc.stub.AbstractStub.StubFactory<BookServiceStub>() {
        @java.lang.Override
        public BookServiceStub newStub(io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
          return new BookServiceStub(channel, callOptions);
        }
      };
    return BookServiceStub.newStub(factory, channel);
  }

  /**
   * Creates a new blocking-style stub that supports unary and streaming output calls on the service
   */
  public static BookServiceBlockingStub newBlockingStub(
      io.grpc.Channel channel) {
    io.grpc.stub.AbstractStub.StubFactory<BookServiceBlockingStub> factory =
      new io.grpc.stub.AbstractStub.StubFactory<BookServiceBlockingStub>() {
        @java.lang.Override
        public BookServiceBlockingStub newStub(io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
          return new BookServiceBlockingStub(channel, callOptions);
        }
      };
    return BookServiceBlockingStub.newStub(factory, channel);
  }

  /**
   * Creates a new ListenableFuture-style stub that supports unary calls on the service
   */
  public static BookServiceFutureStub newFutureStub(
      io.grpc.Channel channel) {
    io.grpc.stub.AbstractStub.StubFactory<BookServiceFutureStub> factory =
      new io.grpc.stub.AbstractStub.StubFactory<BookServiceFutureStub>() {
        @java.lang.Override
        public BookServiceFutureStub newStub(io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
          return new BookServiceFutureStub(channel, callOptions);
        }
      };
    return BookServiceFutureStub.newStub(factory, channel);
  }

  /**
   */
  public interface AsyncService {

    /**
     * <pre>
     * Unary: get a single book by ID
     * </pre>
     */
    default void getBook(com.grpc.proto.GetBookRequest request,
        io.grpc.stub.StreamObserver<com.grpc.proto.Book> responseObserver) {
      io.grpc.stub.ServerCalls.asyncUnimplementedUnaryCall(getGetBookMethod(), responseObserver);
    }

    /**
     * <pre>
     * Unary: create a book
     * </pre>
     */
    default void createBook(com.grpc.proto.CreateBookRequest request,
        io.grpc.stub.StreamObserver<com.grpc.proto.Book> responseObserver) {
      io.grpc.stub.ServerCalls.asyncUnimplementedUnaryCall(getCreateBookMethod(), responseObserver);
    }

    /**
     * <pre>
     * Unary: update a book
     * </pre>
     */
    default void updateBook(com.grpc.proto.UpdateBookRequest request,
        io.grpc.stub.StreamObserver<com.grpc.proto.Book> responseObserver) {
      io.grpc.stub.ServerCalls.asyncUnimplementedUnaryCall(getUpdateBookMethod(), responseObserver);
    }

    /**
     * <pre>
     * Unary: delete a book
     * </pre>
     */
    default void deleteBook(com.grpc.proto.DeleteBookRequest request,
        io.grpc.stub.StreamObserver<com.grpc.proto.DeleteBookResponse> responseObserver) {
      io.grpc.stub.ServerCalls.asyncUnimplementedUnaryCall(getDeleteBookMethod(), responseObserver);
    }

    /**
     * <pre>
     * Server-streaming: stream all books matching a filter
     * </pre>
     */
    default void listBooks(com.grpc.proto.ListBooksRequest request,
        io.grpc.stub.StreamObserver<com.grpc.proto.Book> responseObserver) {
      io.grpc.stub.ServerCalls.asyncUnimplementedUnaryCall(getListBooksMethod(), responseObserver);
    }

    /**
     * <pre>
     * Client-streaming: send many books, get a summary back
     * </pre>
     */
    default io.grpc.stub.StreamObserver<com.grpc.proto.CreateBookRequest> createBooks(
        io.grpc.stub.StreamObserver<com.grpc.proto.CreateBooksResponse> responseObserver) {
      return io.grpc.stub.ServerCalls.asyncUnimplementedStreamingCall(getCreateBooksMethod(), responseObserver);
    }

    /**
     * <pre>
     * Bidirectional streaming: chat-style interaction
     * </pre>
     */
    default io.grpc.stub.StreamObserver<com.grpc.proto.BookChatMessage> bookChat(
        io.grpc.stub.StreamObserver<com.grpc.proto.BookChatMessage> responseObserver) {
      return io.grpc.stub.ServerCalls.asyncUnimplementedStreamingCall(getBookChatMethod(), responseObserver);
    }
  }

  /**
   * Base class for the server implementation of the service BookService.
   */
  public static abstract class BookServiceImplBase
      implements io.grpc.BindableService, AsyncService {

    @java.lang.Override public final io.grpc.ServerServiceDefinition bindService() {
      return BookServiceGrpc.bindService(this);
    }
  }

  /**
   * A stub to allow clients to do asynchronous rpc calls to service BookService.
   */
  public static final class BookServiceStub
      extends io.grpc.stub.AbstractAsyncStub<BookServiceStub> {
    private BookServiceStub(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      super(channel, callOptions);
    }

    @java.lang.Override
    protected BookServiceStub build(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      return new BookServiceStub(channel, callOptions);
    }

    /**
     * <pre>
     * Unary: get a single book by ID
     * </pre>
     */
    public void getBook(com.grpc.proto.GetBookRequest request,
        io.grpc.stub.StreamObserver<com.grpc.proto.Book> responseObserver) {
      io.grpc.stub.ClientCalls.asyncUnaryCall(
          getChannel().newCall(getGetBookMethod(), getCallOptions()), request, responseObserver);
    }

    /**
     * <pre>
     * Unary: create a book
     * </pre>
     */
    public void createBook(com.grpc.proto.CreateBookRequest request,
        io.grpc.stub.StreamObserver<com.grpc.proto.Book> responseObserver) {
      io.grpc.stub.ClientCalls.asyncUnaryCall(
          getChannel().newCall(getCreateBookMethod(), getCallOptions()), request, responseObserver);
    }

    /**
     * <pre>
     * Unary: update a book
     * </pre>
     */
    public void updateBook(com.grpc.proto.UpdateBookRequest request,
        io.grpc.stub.StreamObserver<com.grpc.proto.Book> responseObserver) {
      io.grpc.stub.ClientCalls.asyncUnaryCall(
          getChannel().newCall(getUpdateBookMethod(), getCallOptions()), request, responseObserver);
    }

    /**
     * <pre>
     * Unary: delete a book
     * </pre>
     */
    public void deleteBook(com.grpc.proto.DeleteBookRequest request,
        io.grpc.stub.StreamObserver<com.grpc.proto.DeleteBookResponse> responseObserver) {
      io.grpc.stub.ClientCalls.asyncUnaryCall(
          getChannel().newCall(getDeleteBookMethod(), getCallOptions()), request, responseObserver);
    }

    /**
     * <pre>
     * Server-streaming: stream all books matching a filter
     * </pre>
     */
    public void listBooks(com.grpc.proto.ListBooksRequest request,
        io.grpc.stub.StreamObserver<com.grpc.proto.Book> responseObserver) {
      io.grpc.stub.ClientCalls.asyncServerStreamingCall(
          getChannel().newCall(getListBooksMethod(), getCallOptions()), request, responseObserver);
    }

    /**
     * <pre>
     * Client-streaming: send many books, get a summary back
     * </pre>
     */
    public io.grpc.stub.StreamObserver<com.grpc.proto.CreateBookRequest> createBooks(
        io.grpc.stub.StreamObserver<com.grpc.proto.CreateBooksResponse> responseObserver) {
      return io.grpc.stub.ClientCalls.asyncClientStreamingCall(
          getChannel().newCall(getCreateBooksMethod(), getCallOptions()), responseObserver);
    }

    /**
     * <pre>
     * Bidirectional streaming: chat-style interaction
     * </pre>
     */
    public io.grpc.stub.StreamObserver<com.grpc.proto.BookChatMessage> bookChat(
        io.grpc.stub.StreamObserver<com.grpc.proto.BookChatMessage> responseObserver) {
      return io.grpc.stub.ClientCalls.asyncBidiStreamingCall(
          getChannel().newCall(getBookChatMethod(), getCallOptions()), responseObserver);
    }
  }

  /**
   * A stub to allow clients to do synchronous rpc calls to service BookService.
   */
  public static final class BookServiceBlockingStub
      extends io.grpc.stub.AbstractBlockingStub<BookServiceBlockingStub> {
    private BookServiceBlockingStub(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      super(channel, callOptions);
    }

    @java.lang.Override
    protected BookServiceBlockingStub build(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      return new BookServiceBlockingStub(channel, callOptions);
    }

    /**
     * <pre>
     * Unary: get a single book by ID
     * </pre>
     */
    public com.grpc.proto.Book getBook(com.grpc.proto.GetBookRequest request) {
      return io.grpc.stub.ClientCalls.blockingUnaryCall(
          getChannel(), getGetBookMethod(), getCallOptions(), request);
    }

    /**
     * <pre>
     * Unary: create a book
     * </pre>
     */
    public com.grpc.proto.Book createBook(com.grpc.proto.CreateBookRequest request) {
      return io.grpc.stub.ClientCalls.blockingUnaryCall(
          getChannel(), getCreateBookMethod(), getCallOptions(), request);
    }

    /**
     * <pre>
     * Unary: update a book
     * </pre>
     */
    public com.grpc.proto.Book updateBook(com.grpc.proto.UpdateBookRequest request) {
      return io.grpc.stub.ClientCalls.blockingUnaryCall(
          getChannel(), getUpdateBookMethod(), getCallOptions(), request);
    }

    /**
     * <pre>
     * Unary: delete a book
     * </pre>
     */
    public com.grpc.proto.DeleteBookResponse deleteBook(com.grpc.proto.DeleteBookRequest request) {
      return io.grpc.stub.ClientCalls.blockingUnaryCall(
          getChannel(), getDeleteBookMethod(), getCallOptions(), request);
    }

    /**
     * <pre>
     * Server-streaming: stream all books matching a filter
     * </pre>
     */
    public java.util.Iterator<com.grpc.proto.Book> listBooks(
        com.grpc.proto.ListBooksRequest request) {
      return io.grpc.stub.ClientCalls.blockingServerStreamingCall(
          getChannel(), getListBooksMethod(), getCallOptions(), request);
    }
  }

  /**
   * A stub to allow clients to do ListenableFuture-style rpc calls to service BookService.
   */
  public static final class BookServiceFutureStub
      extends io.grpc.stub.AbstractFutureStub<BookServiceFutureStub> {
    private BookServiceFutureStub(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      super(channel, callOptions);
    }

    @java.lang.Override
    protected BookServiceFutureStub build(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      return new BookServiceFutureStub(channel, callOptions);
    }

    /**
     * <pre>
     * Unary: get a single book by ID
     * </pre>
     */
    public com.google.common.util.concurrent.ListenableFuture<com.grpc.proto.Book> getBook(
        com.grpc.proto.GetBookRequest request) {
      return io.grpc.stub.ClientCalls.futureUnaryCall(
          getChannel().newCall(getGetBookMethod(), getCallOptions()), request);
    }

    /**
     * <pre>
     * Unary: create a book
     * </pre>
     */
    public com.google.common.util.concurrent.ListenableFuture<com.grpc.proto.Book> createBook(
        com.grpc.proto.CreateBookRequest request) {
      return io.grpc.stub.ClientCalls.futureUnaryCall(
          getChannel().newCall(getCreateBookMethod(), getCallOptions()), request);
    }

    /**
     * <pre>
     * Unary: update a book
     * </pre>
     */
    public com.google.common.util.concurrent.ListenableFuture<com.grpc.proto.Book> updateBook(
        com.grpc.proto.UpdateBookRequest request) {
      return io.grpc.stub.ClientCalls.futureUnaryCall(
          getChannel().newCall(getUpdateBookMethod(), getCallOptions()), request);
    }

    /**
     * <pre>
     * Unary: delete a book
     * </pre>
     */
    public com.google.common.util.concurrent.ListenableFuture<com.grpc.proto.DeleteBookResponse> deleteBook(
        com.grpc.proto.DeleteBookRequest request) {
      return io.grpc.stub.ClientCalls.futureUnaryCall(
          getChannel().newCall(getDeleteBookMethod(), getCallOptions()), request);
    }
  }

  private static final int METHODID_GET_BOOK = 0;
  private static final int METHODID_CREATE_BOOK = 1;
  private static final int METHODID_UPDATE_BOOK = 2;
  private static final int METHODID_DELETE_BOOK = 3;
  private static final int METHODID_LIST_BOOKS = 4;
  private static final int METHODID_CREATE_BOOKS = 5;
  private static final int METHODID_BOOK_CHAT = 6;

  private static final class MethodHandlers<Req, Resp> implements
      io.grpc.stub.ServerCalls.UnaryMethod<Req, Resp>,
      io.grpc.stub.ServerCalls.ServerStreamingMethod<Req, Resp>,
      io.grpc.stub.ServerCalls.ClientStreamingMethod<Req, Resp>,
      io.grpc.stub.ServerCalls.BidiStreamingMethod<Req, Resp> {
    private final AsyncService serviceImpl;
    private final int methodId;

    MethodHandlers(AsyncService serviceImpl, int methodId) {
      this.serviceImpl = serviceImpl;
      this.methodId = methodId;
    }

    @java.lang.Override
    @java.lang.SuppressWarnings("unchecked")
    public void invoke(Req request, io.grpc.stub.StreamObserver<Resp> responseObserver) {
      switch (methodId) {
        case METHODID_GET_BOOK:
          serviceImpl.getBook((com.grpc.proto.GetBookRequest) request,
              (io.grpc.stub.StreamObserver<com.grpc.proto.Book>) responseObserver);
          break;
        case METHODID_CREATE_BOOK:
          serviceImpl.createBook((com.grpc.proto.CreateBookRequest) request,
              (io.grpc.stub.StreamObserver<com.grpc.proto.Book>) responseObserver);
          break;
        case METHODID_UPDATE_BOOK:
          serviceImpl.updateBook((com.grpc.proto.UpdateBookRequest) request,
              (io.grpc.stub.StreamObserver<com.grpc.proto.Book>) responseObserver);
          break;
        case METHODID_DELETE_BOOK:
          serviceImpl.deleteBook((com.grpc.proto.DeleteBookRequest) request,
              (io.grpc.stub.StreamObserver<com.grpc.proto.DeleteBookResponse>) responseObserver);
          break;
        case METHODID_LIST_BOOKS:
          serviceImpl.listBooks((com.grpc.proto.ListBooksRequest) request,
              (io.grpc.stub.StreamObserver<com.grpc.proto.Book>) responseObserver);
          break;
        default:
          throw new AssertionError();
      }
    }

    @java.lang.Override
    @java.lang.SuppressWarnings("unchecked")
    public io.grpc.stub.StreamObserver<Req> invoke(
        io.grpc.stub.StreamObserver<Resp> responseObserver) {
      switch (methodId) {
        case METHODID_CREATE_BOOKS:
          return (io.grpc.stub.StreamObserver<Req>) serviceImpl.createBooks(
              (io.grpc.stub.StreamObserver<com.grpc.proto.CreateBooksResponse>) responseObserver);
        case METHODID_BOOK_CHAT:
          return (io.grpc.stub.StreamObserver<Req>) serviceImpl.bookChat(
              (io.grpc.stub.StreamObserver<com.grpc.proto.BookChatMessage>) responseObserver);
        default:
          throw new AssertionError();
      }
    }
  }

  public static final io.grpc.ServerServiceDefinition bindService(AsyncService service) {
    return io.grpc.ServerServiceDefinition.builder(getServiceDescriptor())
        .addMethod(
          getGetBookMethod(),
          io.grpc.stub.ServerCalls.asyncUnaryCall(
            new MethodHandlers<
              com.grpc.proto.GetBookRequest,
              com.grpc.proto.Book>(
                service, METHODID_GET_BOOK)))
        .addMethod(
          getCreateBookMethod(),
          io.grpc.stub.ServerCalls.asyncUnaryCall(
            new MethodHandlers<
              com.grpc.proto.CreateBookRequest,
              com.grpc.proto.Book>(
                service, METHODID_CREATE_BOOK)))
        .addMethod(
          getUpdateBookMethod(),
          io.grpc.stub.ServerCalls.asyncUnaryCall(
            new MethodHandlers<
              com.grpc.proto.UpdateBookRequest,
              com.grpc.proto.Book>(
                service, METHODID_UPDATE_BOOK)))
        .addMethod(
          getDeleteBookMethod(),
          io.grpc.stub.ServerCalls.asyncUnaryCall(
            new MethodHandlers<
              com.grpc.proto.DeleteBookRequest,
              com.grpc.proto.DeleteBookResponse>(
                service, METHODID_DELETE_BOOK)))
        .addMethod(
          getListBooksMethod(),
          io.grpc.stub.ServerCalls.asyncServerStreamingCall(
            new MethodHandlers<
              com.grpc.proto.ListBooksRequest,
              com.grpc.proto.Book>(
                service, METHODID_LIST_BOOKS)))
        .addMethod(
          getCreateBooksMethod(),
          io.grpc.stub.ServerCalls.asyncClientStreamingCall(
            new MethodHandlers<
              com.grpc.proto.CreateBookRequest,
              com.grpc.proto.CreateBooksResponse>(
                service, METHODID_CREATE_BOOKS)))
        .addMethod(
          getBookChatMethod(),
          io.grpc.stub.ServerCalls.asyncBidiStreamingCall(
            new MethodHandlers<
              com.grpc.proto.BookChatMessage,
              com.grpc.proto.BookChatMessage>(
                service, METHODID_BOOK_CHAT)))
        .build();
  }

  private static abstract class BookServiceBaseDescriptorSupplier
      implements io.grpc.protobuf.ProtoFileDescriptorSupplier, io.grpc.protobuf.ProtoServiceDescriptorSupplier {
    BookServiceBaseDescriptorSupplier() {}

    @java.lang.Override
    public com.google.protobuf.Descriptors.FileDescriptor getFileDescriptor() {
      return com.grpc.proto.BookProto.getDescriptor();
    }

    @java.lang.Override
    public com.google.protobuf.Descriptors.ServiceDescriptor getServiceDescriptor() {
      return getFileDescriptor().findServiceByName("BookService");
    }
  }

  private static final class BookServiceFileDescriptorSupplier
      extends BookServiceBaseDescriptorSupplier {
    BookServiceFileDescriptorSupplier() {}
  }

  private static final class BookServiceMethodDescriptorSupplier
      extends BookServiceBaseDescriptorSupplier
      implements io.grpc.protobuf.ProtoMethodDescriptorSupplier {
    private final java.lang.String methodName;

    BookServiceMethodDescriptorSupplier(java.lang.String methodName) {
      this.methodName = methodName;
    }

    @java.lang.Override
    public com.google.protobuf.Descriptors.MethodDescriptor getMethodDescriptor() {
      return getServiceDescriptor().findMethodByName(methodName);
    }
  }

  private static volatile io.grpc.ServiceDescriptor serviceDescriptor;

  public static io.grpc.ServiceDescriptor getServiceDescriptor() {
    io.grpc.ServiceDescriptor result = serviceDescriptor;
    if (result == null) {
      synchronized (BookServiceGrpc.class) {
        result = serviceDescriptor;
        if (result == null) {
          serviceDescriptor = result = io.grpc.ServiceDescriptor.newBuilder(SERVICE_NAME)
              .setSchemaDescriptor(new BookServiceFileDescriptorSupplier())
              .addMethod(getGetBookMethod())
              .addMethod(getCreateBookMethod())
              .addMethod(getUpdateBookMethod())
              .addMethod(getDeleteBookMethod())
              .addMethod(getListBooksMethod())
              .addMethod(getCreateBooksMethod())
              .addMethod(getBookChatMethod())
              .build();
        }
      }
    }
    return result;
  }
}
