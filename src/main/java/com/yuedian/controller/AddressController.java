package com.yuedian.controller;

import com.yuedian.common.ApiResponse;
import com.yuedian.dto.Requests;
import com.yuedian.security.RequireRole;
import com.yuedian.security.Role;
import com.yuedian.service.AddressService;
import com.yuedian.vo.Views;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/addresses")
@RequireRole(Role.USER)
@RequiredArgsConstructor
public class AddressController {

    private final AddressService addressService;

    @GetMapping
    public ApiResponse<List<Views.Address>> list() {
        return ApiResponse.ok(addressService.list());
    }

    @PostMapping
    public ApiResponse<Views.Address> create(@Valid @RequestBody Requests.Address request) {
        return ApiResponse.ok(addressService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<Views.Address> update(@PathVariable Long id,
                                              @Valid @RequestBody Requests.Address request) {
        return ApiResponse.ok(addressService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        addressService.delete(id);
        return ApiResponse.ok();
    }
}
