import request from "@/utils/request";

export function adSlotPlansService() {
  return request.get("/adSlotOrder/plans");
}

export function adSlotOrderCreateService({ leaseTerm }) {
  return request.post("/adSlotOrder/createOrder", { leaseTerm }, { showErrorAlert: false });
}

export function adSlotOrderConfirmPaymentService(orderId) {
  return request.post("/adSlotOrder/confirmPayment", null, {
    params: { orderId },
    showErrorAlert: false,
  });
}

export function adSlotOrderFindUsable(userId) {
  return request.get("/adSlotOrder/getUsableAdSlot", {
    params: userId ? { userId } : {},
  });
}

export function adSlotOrderMyOrdersService() {
  return request.get("/adSlotOrder/myOrders");
}
