import { Component, type ErrorInfo, type ReactNode } from 'react'
import { PageState } from '../components/ui/PageState'

type Props = { children: ReactNode }
type State = { errorMessage: string | null }

export class ErrorBoundary extends Component<Props, State> {
  state: State = { errorMessage: null }

  static getDerivedStateFromError(error: unknown): State {
    return {
      errorMessage: error instanceof Error && error.message
        ? error.message
        : 'Đã xảy ra lỗi hiển thị ngoài ý muốn.',
    }
  }

  componentDidCatch(error: unknown, info: ErrorInfo) {
    console.error('React ErrorBoundary caught:', error, info)
  }

  render() {
    if (this.state.errorMessage) {
      return (
        <main className="shell">
          <PageState
            kind="error"
            title="Giao diện gặp sự cố tạm thời"
            description={this.state.errorMessage}
            onRetry={() => this.setState({ errorMessage: null })}
          />
        </main>
      )
    }
    return this.props.children
  }
}
