"use client";

import { useQuery } from "@tanstack/react-query";
import { modelsApi } from "@/lib/api/endpoints";

export function useModels() {
  return useQuery({ queryKey: ["models"], queryFn: modelsApi.list, staleTime: 60_000 });
}

export function useAvailableModels() {
  return useQuery({ queryKey: ["models", "available"], queryFn: modelsApi.available, staleTime: 60_000 });
}

export function useProviders() {
  return useQuery({ queryKey: ["providers"], queryFn: modelsApi.providers, staleTime: 60_000 });
}
