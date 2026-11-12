package com.store.management.controller;

import com.store.management.dto.ApiErrorResponse;
import com.store.management.dto.ProductRequest;
import com.store.management.dto.ProductResponse;
import com.store.management.dto.StockAvailabilityResponse;
import com.store.management.dto.StockUpdateRequest;
import com.store.management.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping(value = "/api/products", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Products", description = "Product management and inventory operations")
public class ProductController {

    private static final String NOT_FOUND_EXAMPLE = """
            {"timestamp":"2026-01-15T10:15:30Z","status":404,"error":"Not Found",
             "message":"Product not found with id 42","path":"/api/products/42"}""";
    private static final String VALIDATION_EXAMPLE = """
            {"timestamp":"2026-01-15T10:15:30Z","status":400,"error":"Bad Request",
             "message":"Validation failed","path":"/api/products",
             "fieldErrors":{"name":"Name is required","price":"Price must be greater than 0"}}""";
    private static final String DUPLICATE_SKU_EXAMPLE = """
            {"timestamp":"2026-01-15T10:15:30Z","status":409,"error":"Conflict",
             "message":"A product with SKU 'MOUSE-WL-001' already exists","path":"/api/products"}""";
    private static final String INSUFFICIENT_STOCK_EXAMPLE = """
            {"timestamp":"2026-01-15T10:15:30Z","status":409,"error":"Conflict",
             "message":"Insufficient stock for product 1: available 3, requested 5",
             "path":"/api/products/1/stock/decrease"}""";

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    @Operation(summary = "List products",
            description = "Returns all products. Use 'name' for a case-insensitive partial name search "
                    + "and 'category' for a case-insensitive exact category filter. Both may be combined.")
    @ApiResponse(responseCode = "200", description = "Products found")
    public List<ProductResponse> getAll(
            @Parameter(description = "Partial product name to search for", example = "mouse")
            @RequestParam(required = false) String name,
            @Parameter(description = "Category to filter by", example = "Electronics")
            @RequestParam(required = false) String category) {
        return productService.findAll(name, category);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a product by ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Product found"),
            @ApiResponse(responseCode = "404", description = "Product not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class),
                            examples = @ExampleObject(value = NOT_FOUND_EXAMPLE)))
    })
    public ProductResponse getById(@PathVariable Long id) {
        return productService.findById(id);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create a product")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Product created"),
            @ApiResponse(responseCode = "400", description = "Invalid input",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class),
                            examples = @ExampleObject(value = VALIDATION_EXAMPLE))),
            @ApiResponse(responseCode = "409", description = "SKU already exists",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class),
                            examples = @ExampleObject(value = DUPLICATE_SKU_EXAMPLE)))
    })
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        ProductResponse created = productService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Update a product", description = "Replaces all editable fields of the product.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Product updated"),
            @ApiResponse(responseCode = "400", description = "Invalid input",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Product not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "SKU already used by another product",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ProductResponse update(@PathVariable Long id, @Valid @RequestBody ProductRequest request) {
        return productService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a product")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Product deleted"),
            @ApiResponse(responseCode = "404", description = "Product not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public void delete(@PathVariable Long id) {
        productService.delete(id);
    }

    @GetMapping("/{id}/stock")
    @Operation(summary = "Check available stock",
            description = "Returns the current stock. Supply 'quantity' to check whether that many units are available.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Stock information"),
            @ApiResponse(responseCode = "400", description = "Invalid quantity",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Product not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public StockAvailabilityResponse checkStock(
            @PathVariable Long id,
            @Parameter(description = "Quantity to check availability for", example = "5")
            @RequestParam(required = false) @Positive(message = "Quantity must be greater than 0") Integer quantity) {
        return productService.checkStock(id, quantity);
    }

    @PostMapping(value = "/{id}/stock/increase", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Increase product stock")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Stock increased"),
            @ApiResponse(responseCode = "400", description = "Invalid quantity",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Product not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ProductResponse increaseStock(@PathVariable Long id, @Valid @RequestBody StockUpdateRequest request) {
        return productService.increaseStock(id, request.quantity());
    }

    @PostMapping(value = "/{id}/stock/decrease", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Decrease product stock", description = "Fails with 409 if stock would become negative.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Stock decreased"),
            @ApiResponse(responseCode = "400", description = "Invalid quantity",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Product not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Insufficient stock",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class),
                            examples = @ExampleObject(value = INSUFFICIENT_STOCK_EXAMPLE)))
    })
    public ProductResponse decreaseStock(@PathVariable Long id, @Valid @RequestBody StockUpdateRequest request) {
        return productService.decreaseStock(id, request.quantity());
    }
}
