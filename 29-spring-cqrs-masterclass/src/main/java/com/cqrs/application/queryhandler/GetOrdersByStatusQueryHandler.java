package com.cqrs.application.queryhandler;

import com.cqrs.application.query.GetOrdersByStatusQuery;
import com.cqrs.cqrs.QueryHandler;
import com.cqrs.readmodel.OrderView;
import com.cqrs.readmodel.OrderViewRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@Transactional(readOnly = true)
public class GetOrdersByStatusQueryHandler implements QueryHandler<GetOrdersByStatusQuery, List<OrderView>> {

    private final OrderViewRepository orderViewRepository;

    public GetOrdersByStatusQueryHandler(OrderViewRepository orderViewRepository) {
        this.orderViewRepository = orderViewRepository;
    }

    @Override
    public List<OrderView> handle(GetOrdersByStatusQuery query) {
        return orderViewRepository.findByStatusOrderByCreatedAtDesc(query.getStatus());
    }

    @Override
    public Class<GetOrdersByStatusQuery> getQueryType() {
        return GetOrdersByStatusQuery.class;
    }
}
