"use client";

import * as React from "react";
import { Slot } from "@radix-ui/react-slot";
import { cva, type VariantProps } from "class-variance-authority";
import { cn } from "@/lib/utils";

const buttonVariants = cva(
  "inline-flex items-center justify-center gap-2 whitespace-nowrap rounded-pill text-small font-medium transition-colors disabled:pointer-events-none disabled:opacity-45 [&_svg]:size-4 [&_svg]:shrink-0",
  {
    variants: {
      variant: {
        primary: "bg-ink text-canvas hover:bg-ink/88",
        secondary: "border border-hairline bg-surface text-ink hover:bg-surface-muted",
        ghost: "text-muted hover:bg-surface-muted hover:text-ink",
        quiet: "text-soft hover:bg-surface-muted hover:text-ink",
        outline: "border border-hairline bg-transparent text-ink hover:bg-surface-muted",
        danger: "border border-transparent bg-danger/10 text-danger hover:bg-danger/16",
      },
      size: {
        sm: "h-8 px-3 text-caption",
        md: "h-9 px-4",
        lg: "h-11 px-6",
        icon: "h-8 w-8 p-0",
        "icon-sm": "h-7 w-7 p-0",
      },
    },
    defaultVariants: { variant: "secondary", size: "md" },
  },
);

export interface ButtonProps
  extends React.ButtonHTMLAttributes<HTMLButtonElement>,
    VariantProps<typeof buttonVariants> {
  asChild?: boolean;
}

export const Button = React.forwardRef<HTMLButtonElement, ButtonProps>(
  ({ className, variant, size, asChild = false, ...props }, ref) => {
    const Comp = asChild ? Slot : "button";
    return <Comp ref={ref} className={cn(buttonVariants({ variant, size }), className)} {...props} />;
  },
);
Button.displayName = "Button";
