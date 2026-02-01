package com.indoorfarming.service;

import com.indoorfarming.dto.DashboardSalesDto;
import com.indoorfarming.dto.DashboardStatsDto;
import com.indoorfarming.entity.ListingStatus;
import com.indoorfarming.entity.Role;
import com.indoorfarming.entity.User;
import com.indoorfarming.repository.MarketplaceCropRepository;
import com.indoorfarming.repository.OrderRepository;
import com.indoorfarming.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final MarketplaceCropRepository cropRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;

    @Override
    public DashboardStatsDto getUserStats(User user) {
        DashboardStatsDto stats = new DashboardStatsDto();

        // For SUBSCRIBED_VENDOR - count both products AND crops
        if (user.getRole() == Role.SUBSCRIBED_VENDOR) {
            int totalProducts = productRepository.findByVendor(user).size();
            int activeCrops = cropRepository.findByFarmerAndStatus(user, ListingStatus.ACTIVE).size();
            stats.setTotalProductsCount(totalProducts);
            stats.setActiveCropsCount(activeCrops);
        }
        // For farmers/subscribed users/registered users - count active crop listings
        else if (user.getRole() == Role.SUBSCRIBED_USER ||
            user.getRole() == Role.REGISTERED_USER) {
            int activeCrops = cropRepository.findByFarmerAndStatus(user, ListingStatus.ACTIVE).size();
            stats.setActiveCropsCount(activeCrops);
            stats.setTotalProductsCount(0);
        }
        // For vendors - count total products only
        else if (user.getRole() == Role.VENDOR) {
            int totalProducts = productRepository.findByVendor(user).size();
            stats.setActiveCropsCount(0);
            stats.setTotalProductsCount(totalProducts);
        }
        // For other roles (including ADMIN)
        else {
            stats.setActiveCropsCount(0);
            stats.setTotalProductsCount(0);
        }

        return stats;
    }

    @Override
    public List<DashboardSalesDto> getUserSalesLast30Days(User user) {
        LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);
        
        // Get orders from last 30 days for this user
        List<com.indoorfarming.entity.Order> orders = orderRepository
                .findByBuyerAndOrderDateAfter(user, thirtyDaysAgo);

        // Group by date and sum amounts
        Map<LocalDate, Double> amountByDate = new java.util.HashMap<>();
        Map<LocalDate, Integer> quantityByDate = new java.util.HashMap<>();

        for (com.indoorfarming.entity.Order order : orders) {
            LocalDate date = order.getOrderDate().toLocalDate();
            amountByDate.merge(date, order.getTotalAmount(), Double::sum);
            
            // Calculate total quantity from order items
            int orderQuantity = order.getItems() != null ? 
                order.getItems().stream().mapToInt(item -> item.getQuantity()).sum() : 0;
            quantityByDate.merge(date, orderQuantity, (a, b) -> a + b);
        }

        // Convert to list of DTOs
        List<DashboardSalesDto> salesData = new ArrayList<>();
        for (LocalDate date : amountByDate.keySet()) {
            DashboardSalesDto dto = new DashboardSalesDto();
            dto.setDate(date);
            dto.setTotalAmount(amountByDate.get(date));
            dto.setTotalQuantity(quantityByDate.get(date));
            salesData.add(dto);
        }

        // Sort by date
        salesData.sort((a, b) -> a.getDate().compareTo(b.getDate()));
        
        return salesData;
    }
}
