import { type HTMLAttributes, type ReactNode } from "react";
import "./Card.css";

interface CardProps extends HTMLAttributes<HTMLDivElement> {
  interactive?: boolean;
  padding?: "sm" | "md" | "lg" | "xl";
  children: ReactNode;
}

export function Card({ interactive, padding = "md", className, children, ...rest }: CardProps) {
  const classes = [
    "card",
    `card--padding-${padding}`,
    interactive ? "card--interactive" : "",
    className,
  ]
    .filter(Boolean)
    .join(" ");

  return (
    <div className={classes} {...rest}>
      {children}
    </div>
  );
}
